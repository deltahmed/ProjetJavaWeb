package fr.projet.philo.etape6.node;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.etape6.protocol.AttributionStrategy;
import fr.projet.philo.etape6.protocol.Effect;
import fr.projet.philo.etape6.protocol.Input;
import fr.projet.philo.etape6.protocol.Message;
import fr.projet.philo.etape6.protocol.NodeState;
import fr.projet.philo.etape6.protocol.ProtocolEngine;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Enveloppe « acteur » du moteur de protocole : TOUTES les entrées (messages HTTP, faim, fin de repas, minuterie) sont
 * déposées dans une file ({@link BlockingQueue}) et traitées PAR UN SEUL THREAD, l'une après l'autre.
 * <p>
 * Pourquoi un seul thread plutôt que des verrous partout : l'état du nœud n'est jamais partagé, donc aucune course ni
 * interblocage interne ; le raisonnement est séquentiel (un message à la fois), ce qui est exactement ce que supposent
 * les preuves. Les contrôleurs HTTP ne font qu'enfiler ; les envois réseau passent par {@link Transport} (autres threads),
 * donc le moteur ne bloque jamais sur le réseau. Coût : le débit d'un nœud est borné par un thread (largement suffisant ici).
 */
public class ProtocolNode implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ProtocolNode.class);

    private final int id;
    private final int n;
    private final Transport transport;
    private final EventEmitter emitter;
    private final AttributionStrategy strategy;
    private final RandomGenerator random;

    private final BlockingQueue<Input> inbox = new LinkedBlockingQueue<>();
    private final Thread actor;
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().factory());
    private volatile Runnable retransmissionHook = () -> { };
    private volatile NodeState state;
    private volatile CompletableFuture<List<Integer>> eating = new CompletableFuture<>();
    private volatile List<Integer> currentForks = List.of();

    public ProtocolNode(int id, int n, Transport transport, EventEmitter emitter, AttributionStrategy strategy,
                        RandomGenerator random, long retransmitMs) {
        this.id = id;
        this.n = n;
        this.transport = transport;
        this.emitter = emitter;
        this.strategy = strategy;
        this.random = random;
        this.state = NodeState.initial(id, n);
        this.actor = Thread.ofPlatform().name("protocol-engine-P" + id).daemon().start(this::loop);
        ticker.scheduleWithFixedDelay(() -> inbox.add(new Input.Timeout()), retransmitMs, retransmitMs, TimeUnit.MILLISECONDS);
    }

    /** Appelé à chaque minuterie qui déclenche une rediffusion (métrique de retransmissions). */
    public void onRetransmission(Runnable hook) {
        this.retransmissionHook = hook;
    }

    // ------------------------------------------------------------------ côté philosophe (ForkAccess)

    /** Choisit la paire, la demande, et BLOQUE jusqu'à détenir les deux jetons. */
    public List<Integer> acquire() throws InterruptedException {
        int[] pair = strategy.choose(id, n, state.demand(), random);
        eating = new CompletableFuture<>();
        // La faim vient d'être estampillée par le philosophe (événement HUNGRY) : c'est la priorité de la demande.
        inbox.add(new Input.Hunger(emitter.lamport().current(), pair[0], pair[1]));
        try {
            currentForks = eating.get();
            return currentForks;
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        }
    }

    public void release() {
        for (int fork : currentForks) {
            emitter.emit(EventType.FORK_RELEASED, List.of(fork), Map.of());
        }
        inbox.add(new Input.Finished());
    }

    public List<Integer> forks() {
        return currentForks;
    }

    // ------------------------------------------------------------------ côté réseau

    /** Appelé par les contrôleurs HTTP : on enfile seulement. */
    public void receive(Message message) {
        switch (message) {
            case Message.Request r -> inbox.add(new Input.RequestReceived(r));
            case Message.Token t -> inbox.add(new Input.TokenReceived(t));
            case Message.Release r -> inbox.add(new Input.ReleaseReceived(r));
        }
    }

    public NodeState state() {
        return state;
    }

    // ------------------------------------------------------------------ boucle de l'acteur

    private void loop() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Input input = inbox.take();
                try {
                    process(input);
                } catch (RuntimeException e) {
                    log.error("entrée {} rejetée : {}", input, e.toString());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void process(Input input) {
        // MDC : philosopherId, lamport et msgId dans chaque ligne de log JSON ⇒ suivre un message de bout en bout
        org.slf4j.MDC.put("philosopherId", emitter.philosopherId());
        org.slf4j.MDC.put("lamport", String.valueOf(state.lamport()));
        org.slf4j.MDC.put("msgId", msgIdOf(input));
        try {
            handle(input);
        } finally {
            org.slf4j.MDC.clear();
        }
    }

    private static String msgIdOf(Input input) {
        return switch (input) {
            case Input.RequestReceived r -> r.message().msgId();
            case Input.TokenReceived t -> t.message().msgId();
            case Input.ReleaseReceived r -> r.message().msgId();
            case Input.TokenAcked a -> Message.tokenId(a.fork(), a.version());
            default -> "";
        };
    }

    private void handle(Input input) {
        if (input instanceof Input.Timeout && (state.phase() == NodeState.Phase.WAITING || !state.inTransit().isEmpty())) {
            retransmissionHook.run();
        }
        mergeVectorClock(input);
        // L'horloge de Lamport du moteur et celle des événements du philosophe sont synchronisées dans les deux sens.
        NodeState before = state.withLamport(Math.max(state.lamport(), emitter.lamport().current()));
        ProtocolEngine.Step step = ProtocolEngine.step(before, input);
        emitter.lamport().advanceTo(step.state().lamport());
        state = step.state();
        for (Effect effect : step.effects()) {
            execute(effect);
        }
    }

    private void mergeVectorClock(Input input) {
        Map<String, Long> remote = switch (input) {
            case Input.RequestReceived r -> r.message().vector();
            case Input.TokenReceived t -> t.message().vector();
            case Input.ReleaseReceived r -> r.message().vector();
            default -> null;
        };
        if (remote != null) {
            emitter.vector().onReceive(emitter.philosopherId(), remote);
        }
    }

    private void execute(Effect effect) {
        switch (effect) {
            case Effect.Requested e -> emitter.emit(EventType.FORK_REQUESTED, List.of(e.fork()), Map.of());
            case Effect.Locked e -> emitter.emit(EventType.FORK_ACQUIRED, List.of(e.fork()), Map.of());
            case Effect.BroadcastRequest e -> {
                emitter.emit(EventType.REQUEST_BROADCAST, e.message().forks(),
                        Map.of("messages", String.valueOf(n - 1), "needed", String.valueOf(e.message().needed()),
                                "ts", String.valueOf(e.message().ts()), "msgId", e.message().msgId()));
                transport.broadcast(stamped(e.message()));
            }
            case Effect.BroadcastRelease e -> {
                emitter.emit(EventType.REQUEST_BROADCAST, List.of(),
                        Map.of("messages", String.valueOf(n - 1), "kind", "RELEASE", "msgId", e.message().msgId()));
                transport.broadcast(stamped(e.message()));
            }
            case Effect.SendToken e -> {
                emitter.emit(EventType.TOKEN_SENT, List.of(e.message().fork()),
                        Map.of("to", "P" + e.to(), "version", String.valueOf(e.message().version()),
                                "msgId", e.message().msgId()));
                Message.Token token = (Message.Token) stamped(e.message());
                transport.send(e.to(), token, () -> inbox.add(new Input.TokenAcked(token.fork(), token.version())));
            }
            case Effect.TokenAccepted e -> emitter.emit(EventType.TOKEN_RECEIVED, List.of(e.fork()),
                    Map.of("from", "P" + e.from(), "version", String.valueOf(e.version())));
            case Effect.StartEating e -> eating.complete(List.of(state.a(), state.b()));
            case Effect.Ignored e -> log.info("message ignoré ({})", e.reason());
        }
    }

    /** Remplit l'horloge vectorielle d'un message sortant (événement d'envoi : le vecteur avance). */
    private Message stamped(Message m) {
        Map<String, Long> v = emitter.vector().tick(emitter.philosopherId());
        return switch (m) {
            case Message.Request r -> new Message.Request(r.msgId(), r.from(), r.ts(), r.seq(), r.forks(), r.needed(), r.lamport(), v);
            case Message.Token t -> new Message.Token(t.msgId(), t.from(), t.fork(), t.version(), t.lastServed(), t.lamport(), v);
            case Message.Release r -> new Message.Release(r.msgId(), r.from(), r.ts(), r.lamport(), v);
        };
    }

    @Override
    public void close() {
        ticker.shutdownNow();
        actor.interrupt();
    }
}
