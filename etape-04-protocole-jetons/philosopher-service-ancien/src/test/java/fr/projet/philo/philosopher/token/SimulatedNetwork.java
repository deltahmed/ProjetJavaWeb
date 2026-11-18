package fr.projet.philo.philosopher.token;

import fr.projet.philo.common.LamportClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Réseau en mémoire avec injection de pannes (pertes, doublons, délais, nœuds en panne) et un
 * AUDITEUR d'exclusion mutuelle indépendant du protocole : il compte les utilisateurs simultanés de chaque fourchette.
 */
class SimulatedNetwork implements AutoCloseable {

    final int n;
    final List<TokenNode> nodes = new ArrayList<>();
    final Set<Integer> down = ConcurrentHashMap.newKeySet();
    final ScheduledExecutorService exec = Executors.newScheduledThreadPool(8);
    final Random random = new Random(42);

    volatile double dropRequest;
    volatile double dropToken;
    volatile double dropAck;
    volatile double duplicateToken;
    volatile int maxDelayMs = 2;

    // --- auditeur ---
    final AtomicIntegerArray usersOfFork;
    final AtomicInteger violations = new AtomicInteger();
    final AtomicInteger mealsTotal = new AtomicInteger();
    final AtomicLong messages = new AtomicLong();

    SimulatedNetwork(int n) {
        this.n = n;
        this.usersOfFork = new AtomicIntegerArray(n);
        for (int i = 0; i < n; i++) {
            nodes.add(new TokenNode(i, n, new NodeTransport(i), new LamportClock()));
        }
        exec.scheduleWithFixedDelay(() -> nodes.forEach(TokenNode::retransmit), 20, 20, TimeUnit.MILLISECONDS);
    }

    private boolean lost(double p) {
        synchronized (random) {
            return random.nextDouble() < p;
        }
    }

    private int delay() {
        synchronized (random) {
            return maxDelayMs <= 0 ? 0 : random.nextInt(maxDelayMs + 1);
        }
    }

    private class NodeTransport implements Transport {
        private final int from;

        NodeTransport(int from) {
            this.from = from;
        }

        @Override
        public void sendRequest(int to, RequestMsg message) {
            messages.incrementAndGet();
            if (down.contains(from) || lost(dropRequest)) {
                return;
            }
            exec.schedule(() -> {
                if (!down.contains(to)) {
                    nodes.get(to).onRequest(message);
                }
            }, delay(), TimeUnit.MILLISECONDS);
        }

        @Override
        public void sendToken(int to, TokenMsg message, Runnable onAck) {
            messages.incrementAndGet();
            if (down.contains(from) || lost(dropToken)) {
                return;
            }
            int copies = lost(duplicateToken) ? 2 : 1; // la livraison peut être dupliquée
            for (int c = 0; c < copies; c++) {
                exec.schedule(() -> {
                    if (down.contains(to)) {
                        return;
                    }
                    nodes.get(to).onToken(message);
                    if (!lost(dropAck)) {
                        exec.schedule(onAck, delay(), TimeUnit.MILLISECONDS);
                    }
                }, delay() + c * 3, TimeUnit.MILLISECONDS);
            }
        }
    }

    /** Un repas audité : incrémente l'usage des deux fourchettes et détecte tout usage simultané. */
    void eat(int x, int y) throws InterruptedException {
        if (usersOfFork.incrementAndGet(x) != 1) {
            violations.incrementAndGet();
        }
        if (usersOfFork.incrementAndGet(y) != 1) {
            violations.incrementAndGet();
        }
        Thread.sleep(1);
        usersOfFork.decrementAndGet(x);
        usersOfFork.decrementAndGet(y);
        mealsTotal.incrementAndGet();
    }

    interface PairRule {
        int[] pair(int philosopher, Random random);
    }

    static PairRule ring(int n) {
        return (i, r) -> new int[]{i, (i + 1) % n};
    }

    static PairRule anyTwo(int n) {
        return (i, r) -> {
            int x = r.nextInt(n);
            int y;
            do {
                y = r.nextInt(n);
            } while (y == x);
            return new int[]{x, y};
        };
    }

    /** Chaque philosophe fait {@code meals} repas ; renvoie le nombre de repas par philosophe. Échoue au timeout (= blocage). */
    int[] run(int meals, PairRule rule, long timeoutSec, boolean startTogether) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CyclicBarrier barrier = new CyclicBarrier(n);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int p = i;
            futures.add(pool.submit(() -> {
                Random r = new Random(p * 31L + 7);
                if (startTogether) {
                    barrier.await();
                }
                int done = 0;
                for (int m = 0; m < meals; m++) {
                    int[] pair = rule.pair(p, r);
                    nodes.get(p).acquire(pair[0], pair[1]);
                    try {
                        eat(pair[0], pair[1]);
                    } finally {
                        nodes.get(p).release();
                    }
                    done++;
                }
                return done;
            }));
        }
        int[] result = new int[n];
        try {
            for (int i = 0; i < n; i++) {
                result[i] = futures.get(i).get(timeoutSec, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        return result;
    }

    @Override
    public void close() {
        exec.shutdownNow();
    }

    Map<Integer, String> states() {
        Map<Integer, String> m = new ConcurrentHashMap<>();
        nodes.forEach(nd -> m.put(nd.id(), nd.snapshot().state()));
        return m;
    }
}
