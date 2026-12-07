package fr.projet.philo.etape33.protocol;

import fr.projet.philo.etape33.protocol.NodeState.Phase;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Réseau SIMULÉ et déterministe (graine) pour exécuter plusieurs moteurs purs ensemble : messages perdus, dupliqués et
 * livrés dans le désordre. Après CHAQUE pas, il vérifie les invariants de sûreté globaux. Aucun thread, aucun sleep.
 */
final class SimulatedNetwork {

    private record InFlight(int to, Input input, int ackTo, Input ack) {
    }

    final int n;
    final Map<Integer, NodeState> nodes = new HashMap<>();
    private final List<InFlight> flight = new ArrayList<>();
    private final Random random;
    private final double loss;
    private final double duplicate;
    final Map<Integer, Integer> mealsLeft = new HashMap<>();
    final Map<Integer, Integer> mealsDone = new HashMap<>();
    private final Map<Integer, long[]> pairs = new HashMap<>();
    long messages;
    long steps;
    private long clock = 1;

    SimulatedNetwork(int n, long seed, double loss, double duplicate) {
        this.n = n;
        this.random = new Random(seed);
        this.loss = loss;
        this.duplicate = duplicate;
        for (int i = 0; i < n; i++) {
            nodes.put(i, NodeState.initial(i, n));
            mealsDone.put(i, 0);
        }
    }

    void everyoneWantsToEat(int meals) {
        for (int i = 0; i < n; i++) {
            mealsLeft.put(i, meals);
            hungry(i);
        }
    }

    private void hungry(int i) {
        if (mealsLeft.get(i) <= 0) {
            return;
        }
        int x = random.nextInt(n);
        int y;
        do {
            y = random.nextInt(n);
        } while (y == x);
        apply(i, new Input.Hunger(clock++ + nodes.get(i).lamport(), x, y));
    }

    boolean finished() {
        return mealsLeft.values().stream().allMatch(m -> m <= 0) && nodes.values().stream().allMatch(s -> s.phase() == Phase.IDLE);
    }

    /** Un pas : livre un message au hasard (désordre), ou déclenche une retransmission. */
    void tick() {
        steps++;
        if (flight.isEmpty() || random.nextInt(10) == 0) {
            apply(random.nextInt(n), new Input.Timeout());      // minuterie de retransmission
            return;
        }
        InFlight m = flight.remove(random.nextInt(flight.size()));
        if (random.nextDouble() < duplicate) {
            flight.add(m);                                      // livraison en double
        }
        apply(m.to(), m.input());
        if (m.ack() != null) {
            apply(m.ackTo(), m.ack());                          // 2xx : accusé de réception
        }
    }

    private void apply(int node, Input input) {
        ProtocolEngine.Step step = ProtocolEngine.step(nodes.get(node), input);
        step.state().checkInvariants();
        nodes.put(node, step.state());
        for (Effect e : step.effects()) {
            switch (e) {
                case Effect.BroadcastRequest b -> {
                    for (int to = 0; to < n; to++) {
                        if (to != node) {
                            send(new InFlight(to, new Input.RequestReceived(b.message()), -1, null));
                        }
                    }
                }
                case Effect.BroadcastRelease b -> {
                    for (int to = 0; to < n; to++) {
                        if (to != node) {
                            send(new InFlight(to, new Input.ReleaseReceived(b.message()), -1, null));
                        }
                    }
                }
                case Effect.SendToken t -> send(new InFlight(t.to(), new Input.TokenReceived(t.message()), node,
                        new Input.TokenAcked(t.message().fork(), t.message().version())));
                case Effect.StartEating s -> {
                    pairs.put(node, new long[] {step.state().a(), step.state().b()});
                }
                default -> { }
            }
        }
        checkGlobalSafety();
        if (step.state().phase() == Phase.EATING && input != null && !(input instanceof Input.Finished)) {
            // le philosophe finit son repas tout de suite : on enchaîne
            mealsLeft.merge(node, -1, Integer::sum);
            mealsDone.merge(node, 1, Integer::sum);
            pairs.remove(node);
            apply(node, new Input.Finished());
            hungry(node);
        }
    }

    private void send(InFlight m) {
        messages++;
        if (random.nextDouble() >= loss) {
            flight.add(m);
        }
    }

    /** SÛRETÉ GLOBALE : au plus un détenteur par jeton ; jamais deux philosophes qui mangent avec la même fourchette. */
    private void checkGlobalSafety() {
        Map<Integer, Integer> holders = new HashMap<>();
        Map<Integer, Integer> eaters = new HashMap<>();
        for (NodeState s : nodes.values()) {
            for (int k : s.held().keySet()) {
                if (holders.put(k, s.id()) != null) {
                    throw new AssertionError("jeton " + k + " détenu par deux nœuds");
                }
            }
            if (s.phase() == Phase.EATING) {
                for (int k : new int[] {s.a(), s.b()}) {
                    if (eaters.put(k, s.id()) != null) {
                        throw new AssertionError("fourchette " + k + " utilisée par deux philosophes");
                    }
                }
            }
        }
    }
}
