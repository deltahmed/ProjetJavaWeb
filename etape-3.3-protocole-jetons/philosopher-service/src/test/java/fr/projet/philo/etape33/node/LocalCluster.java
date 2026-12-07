package fr.projet.philo.etape33.node;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.etape33.TokenForkAccess;
import fr.projet.philo.etape33.protocol.AttributionStrategy;
import fr.projet.philo.etape33.protocol.Message;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

/** N philosophes complets (vrais acteurs, vrais threads) reliés par un transport EN MÉMOIRE, avec pertes optionnelles. */
final class LocalCluster implements AutoCloseable {

    final List<PhilosopherEvent> events = new CopyOnWriteArrayList<>();
    final List<ProtocolNode> nodes = new ArrayList<>();
    final List<Philosopher> philosophers = new ArrayList<>();
    final Map<Integer, Boolean> down = new ConcurrentHashMap<>();
    private final ExecutorService network = Executors.newVirtualThreadPerTaskExecutor();
    private final List<Thread> threads = new ArrayList<>();
    volatile double lossRate;

    LocalCluster(int n, AttributionStrategy strategy, long retransmitMs, double lossRate) {
        this.lossRate = lossRate;
        for (int i = 0; i < n; i++) {
            int self = i;
            Transport transport = new Transport() {
                @Override
                public void broadcast(Message message) {
                    for (int to = 0; to < n; to++) {
                        if (to != self) {
                            send(to, message, () -> { });
                        }
                    }
                }

                @Override
                public void send(int to, Message message, Runnable onAck) {
                    network.submit(() -> {
                        if (down.getOrDefault(to, false) || ThreadLocalRandom.current().nextDouble() < LocalCluster.this.lossRate) {
                            return;                              // message perdu : pas d'accusé
                        }
                        nodes.get(to).receive(message);
                        onAck.run();
                    });
                }
            };
            EventEmitter emitter = new EventEmitter("P" + i, new LamportClock(), events::add, Clock.systemUTC());
            ProtocolNode node = new ProtocolNode(i, n, transport, emitter, strategy, new Random(i), retransmitMs);
            nodes.add(node);
            philosophers.add(new Philosopher("P" + i, emitter, new TokenForkAccess(node), new Random(100 + i), Sleeper.REAL,
                    new Durations(1, 8, 2, 10)));
        }
    }

    void start() {
        for (Philosopher p : philosophers) {
            threads.add(Thread.ofVirtual().start(() -> {
                try {
                    p.runForever();
                } catch (InterruptedException ignored) {
                }
            }));
        }
    }

    long meals(int i) {
        return philosophers.get(i).meals();
    }

    @Override
    public void close() {
        threads.forEach(Thread::interrupt);
        nodes.forEach(ProtocolNode::close);
        network.shutdownNow();
    }
}
