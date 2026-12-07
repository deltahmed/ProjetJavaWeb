package fr.projet.philo.etape33.protocol;

import fr.projet.philo.etape33.protocol.NodeState.Phase;
import fr.projet.philo.etape33.protocol.NodeState.TokenInfo;
import fr.projet.philo.etape33.protocol.NodeState.Transit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CŒUR DU PROTOCOLE : une fonction pure {@code step(état, entrée) → (nouvel état, effets)}.
 * Pas de thread, pas de réseau, pas d'horloge système, pas d'aléatoire : le même état et la même entrée donnent
 * toujours le même résultat, ce qui permet de tester chaque règle (et des exécutions entières sur un réseau simulé).
 * Voir docs/etape-3.3.md pour le pseudo-code, les diagrammes et les preuves.
 *
 * <h3>Principe</h3>
 * Chaque fourchette k a UN jeton unique ; manger = détenir les jetons de ses deux fourchettes. Les demandes sont
 * diffusées avec un horodatage de Lamport et ordonnées par priorité {@code (ts, id)}.
 * <ul>
 *   <li><b>Sûreté</b> : un jeton n'a jamais deux détenteurs (version croissante, envoi après retrait local, doublons ignorés) ;
 *       un jeton verrouillé (en cours de repas ou 1re fourchette de la demande) n'est jamais cédé.</li>
 *   <li><b>Pas d'interblocage</b> : on demande toujours le jeton d'indice le plus petit d'abord, puis le plus grand
 *       (hiérarchie des ressources de Dijkstra) : le graphe d'attente est acyclique.</li>
 *   <li><b>Pas de famine</b> : un détenteur au repos cède son jeton à la demande la plus ancienne {@code (ts, id)}.</li>
 * </ul>
 */
public final class ProtocolEngine {

    /** Résultat d'un pas. */
    public record Step(NodeState state, List<Effect> effects) {
    }

    private ProtocolEngine() {
    }

    public static Step step(NodeState state, Input input) {
        Work w = new Work(state);
        switch (input) {
            case Input.Hunger h -> w.onHunger(h);
            case Input.Finished f -> w.onFinished();
            case Input.RequestReceived r -> w.onRequest(r.message());
            case Input.TokenReceived t -> w.onToken(t.message());
            case Input.ReleaseReceived r -> w.onRelease(r.message());
            case Input.TokenAcked a -> w.onAck(a);
            case Input.Timeout t -> w.onTimeout();
        }
        return new Step(w.freeze(), List.copyOf(w.effects));
    }

    /** Copie modifiable de l'état, le temps d'un pas. Tout ce qui est ici est local à un appel de {@code step}. */
    private static final class Work {
        final int id;
        final int n;
        long lamport;
        Phase phase;
        long ts;
        int seq;
        int a;
        int b;
        int stage;
        final Map<Integer, TokenInfo> held;
        final Map<Integer, Long> versions;
        final Map<Integer, Map<Integer, Long>> served;
        final Map<Integer, Transit> inTransit;
        final Set<Integer> locked;
        final Map<Integer, Map<Integer, Long>> pending;
        long requestsSent;
        long tokensSent;
        long ignored;
        long meals;
        final List<Effect> effects = new ArrayList<>();

        Work(NodeState s) {
            id = s.id();
            n = s.n();
            lamport = s.lamport();
            phase = s.phase();
            ts = s.ts();
            seq = s.seq();
            a = s.a();
            b = s.b();
            stage = s.stage();
            held = new HashMap<>(s.held());
            versions = new HashMap<>(s.versions());
            served = deepCopy(s.served());
            inTransit = new HashMap<>(s.inTransit());
            locked = new HashSet<>(s.locked());
            pending = deepCopy(s.pending());
            requestsSent = s.requestsSent();
            tokensSent = s.tokensSent();
            ignored = s.ignored();
            meals = s.meals();
        }

        NodeState freeze() {
            return new NodeState(id, n, lamport, phase, ts, seq, a, b, stage, Map.copyOf(held), Map.copyOf(versions),
                    freezeDeep(served), Map.copyOf(inTransit), Set.copyOf(locked), freezeDeep(pending),
                    requestsSent, tokensSent, ignored, meals);
        }

        // ---------------------------------------------------------------- entrées côté philosophe

        /** J'ai faim : horodater, mémoriser, diffuser la demande pour le plus petit indice, tenter de le servir. */
        void onHunger(Input.Hunger h) {
            if (phase != Phase.IDLE) {
                throw new IllegalStateException("une demande est déjà en cours");
            }
            if (h.x() == h.y() || h.x() < 0 || h.y() < 0 || h.x() >= n || h.y() >= n) {
                throw new IllegalArgumentException("paire invalide : " + h.x() + "," + h.y());
            }
            // La demande reçoit un horodatage STRICTEMENT supérieur à tout ce que ce nœud a vu : il dépasse donc toujours
            // « dernière demande servie » (≥ 1 même si l'horloge externe vaut encore 0) et deux demandes d'un même nœud
            // sont toujours ordonnées. C'est la règle de Lamport pour un événement local.
            lamport = Math.max(lamport, h.ts()) + 1;
            a = Math.min(h.x(), h.y());      // ORDRE CROISSANT : c'est ce qui exclut l'interblocage
            b = Math.max(h.x(), h.y());
            ts = lamport;
            seq++;
            phase = Phase.WAITING;
            stage = 1;
            pendingOf(a).put(id, ts);
            effects.add(new Effect.Requested(a));
            broadcastRequest(a);
            dispatch(a);
        }

        /** Fin de repas : déverrouiller, prévenir tout le monde, puis donner les jetons aux demandeurs prioritaires. */
        void onFinished() {
            if (phase != Phase.EATING) {
                throw new IllegalStateException("pas en train de manger");
            }
            meals++;
            phase = Phase.IDLE;
            locked.clear();
            lamport++;
            effects.add(new Effect.BroadcastRelease(new Message.Release(Message.releaseId(id, seq), id, ts, lamport, Map.of())));
            dispatch(a);
            dispatch(b);
        }

        // ---------------------------------------------------------------- entrées côté réseau

        void onRequest(Message.Request m) {
            lamport = Math.max(lamport, m.lamport()) + 1;
            int k = m.needed();
            if (m.from() == id || k < 0 || k >= n) {
                return;
            }
            long alreadyServed = served.getOrDefault(k, Map.of()).getOrDefault(m.from(), 0L);
            if (m.ts() <= alreadyServed) {
                ignore("demande déjà servie", m.msgId());     // demande périmée (retransmission tardive)
            } else {
                pendingOf(k).merge(m.from(), m.ts(), Math::max);   // idempotent : rejouer ne change rien
            }
            dispatch(k);
        }

        void onToken(Message.Token m) {
            lamport = Math.max(lamport, m.lamport()) + 1;
            int k = m.fork();
            if (m.version() <= versions.getOrDefault(k, -1L)) {
                ignore("jeton en doublon ou de version périmée", m.msgId());
                return;                                         // déjà vu : sans effet (l'accusé HTTP est quand même renvoyé)
            }
            versions.put(k, m.version());
            held.put(k, new TokenInfo(m.version(), Map.copyOf(m.lastServed())));
            inTransit.remove(k);                                // si j'avais ce jeton en transit, il a manifestement fait le tour
            served.put(k, new HashMap<>(m.lastServed()));
            effects.add(new Effect.TokenAccepted(k, m.version(), m.from()));
            dispatch(k);
        }

        void onRelease(Message.Release m) {
            lamport = Math.max(lamport, m.lamport()) + 1;
            // On oublie les demandes de l'émetteur d'horodatage <= m.ts() ; une demande plus récente (ts supérieur) reste.
            for (Map<Integer, Long> byRequester : pending.values()) {
                byRequester.computeIfPresent(m.from(), (requester, t) -> t <= m.ts() ? null : t);
            }
        }

        void onAck(Input.TokenAcked ack) {
            Transit t = inTransit.get(ack.fork());
            if (t != null && t.version() == ack.version()) {
                inTransit.remove(ack.fork());
            }
        }

        /** Retransmission : même demande (même ts, même seq) et mêmes jetons (même version) → opérations idempotentes. */
        void onTimeout() {
            if (phase == Phase.WAITING) {
                broadcastRequest(stage == 1 ? a : b);
            }
            for (Map.Entry<Integer, Transit> e : inTransit.entrySet()) {
                sendToken(e.getKey(), e.getValue());
            }
        }

        // ---------------------------------------------------------------- règle d'attribution d'un jeton

        /**
         * Décide qui doit détenir le jeton de la fourchette k, à partir des demandes mémorisées.
         * Le jeton va à la demande de plus haute priorité (plus petit {@code (ts, id)}), sauf s'il est verrouillé.
         */
        void dispatch(int k) {
            if (!held.containsKey(k) || locked.contains(k)) {
                return;
            }
            Map<Integer, Long> alreadyServed = served.getOrDefault(k, Map.of());
            int winner = -1;
            long winnerTs = Long.MAX_VALUE;
            for (Map.Entry<Integer, Long> e : pendingOf(k).entrySet()) {
                int requester = e.getKey();
                long t = e.getValue();
                if (t <= alreadyServed.getOrDefault(requester, 0L)) {
                    continue;                                       // déjà servie
                }
                if (t < winnerTs || (t == winnerTs && requester < winner)) {   // ordre total (ts, id)
                    winner = requester;
                    winnerTs = t;
                }
            }
            if (winner == -1) {
                return;                                             // personne ne demande : je garde le jeton au repos
            }
            if (winner == id) {
                takeForMyself(k, winnerTs);
            } else {
                giveAway(k, winner);
            }
        }

        private void takeForMyself(int k, long t) {
            served.computeIfAbsent(k, x -> new HashMap<>()).put(id, t);
            pendingOf(k).remove(id);
            locked.add(k);                                          // verrouillé : jamais cédé avant la fin du repas
            effects.add(new Effect.Locked(k));
            if (k == a && stage == 1) {
                stage = 2;
                pendingOf(b).put(id, ts);
                effects.add(new Effect.Requested(b));
                broadcastRequest(b);
                dispatch(b);
            } else if (k == b && stage == 2) {
                phase = Phase.EATING;
                effects.add(new Effect.StartEating());
            }
        }

        /** Céder le jeton : le retirer de MON état avant tout envoi (sûreté), version + 1, le suivre jusqu'à l'accusé. */
        private void giveAway(int k, int to) {
            TokenInfo token = held.remove(k);
            Map<Integer, Long> lastServed = new HashMap<>(served.getOrDefault(k, Map.of()));
            long version = token.version() + 1;
            versions.put(k, version);
            Transit transit = new Transit(to, version, Map.copyOf(lastServed));
            inTransit.put(k, transit);
            sendToken(k, transit);
        }

        private void sendToken(int k, Transit t) {
            tokensSent++;
            lamport++;
            effects.add(new Effect.SendToken(t.to(), new Message.Token(Message.tokenId(k, t.version()), id, k, t.version(),
                    t.lastServed(), lamport, Map.of())));
        }

        private void broadcastRequest(int needed) {
            requestsSent += n - 1;
            lamport++;
            effects.add(new Effect.BroadcastRequest(new Message.Request(Message.requestId(id, seq, needed), id, ts, seq,
                    List.of(a, b), needed, lamport, Map.of())));
        }

        private void ignore(String reason, String msgId) {
            ignored++;
            effects.add(new Effect.Ignored(reason, msgId));
        }

        private Map<Integer, Long> pendingOf(int k) {
            return pending.computeIfAbsent(k, x -> new HashMap<>());
        }
    }

    private static Map<Integer, Map<Integer, Long>> deepCopy(Map<Integer, Map<Integer, Long>> source) {
        Map<Integer, Map<Integer, Long>> copy = new HashMap<>();
        source.forEach((k, v) -> copy.put(k, new HashMap<>(v)));
        return copy;
    }

    private static Map<Integer, Map<Integer, Long>> freezeDeep(Map<Integer, Map<Integer, Long>> source) {
        Map<Integer, Map<Integer, Long>> copy = new HashMap<>();
        source.forEach((k, v) -> {
            if (!v.isEmpty()) {
                copy.put(k, Map.copyOf(v));
            }
        });
        return Map.copyOf(copy);
    }
}
