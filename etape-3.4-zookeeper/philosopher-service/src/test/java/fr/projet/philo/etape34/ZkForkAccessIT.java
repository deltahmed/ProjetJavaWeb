package fr.projet.philo.etape34;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.commun.Sleeper;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.CuratorFrameworkFactory;
import org.apache.curator.framework.recipes.locks.InterProcessMutex;
import org.apache.curator.retry.ExponentialBackoffRetry;
import org.apache.curator.test.KillSession;
import org.apache.curator.test.TestingServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Intégration avec un VRAI serveur ZooKeeper en mémoire (curator-test) : exclusion mutuelle, équité, panne
 * d'un philosophe (expiration de session ⇒ libération automatique) et détection de perte de connexion.
 */
@Tag("integration")
class ZkForkAccessIT {

    private TestingServer zk;
    private final List<CuratorFramework> clients = new ArrayList<>();

    @BeforeEach
    void start() throws Exception {
        zk = new TestingServer(true);
    }

    @AfterEach
    void stop() throws Exception {
        clients.forEach(CuratorFramework::close);
        zk.close();
    }

    private CuratorFramework client(int sessionMs) {
        CuratorFramework c = CuratorFrameworkFactory.builder().connectString(zk.getConnectString())
                .sessionTimeoutMs(sessionMs).connectionTimeoutMs(3000).retryPolicy(new ExponentialBackoffRetry(100, 5)).build();
        c.start();
        clients.add(c);
        return c;
    }

    @ParameterizedTest
    @ValueSource(strings = {"ordered", "multi"})
    void cinqPhilosophesMangentSansAucuneViolation(String mode) {
        List<PhilosopherEvent> events = new CopyOnWriteArrayList<>();
        List<Thread> threads = new ArrayList<>();
        List<Philosopher> ps = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            EventEmitter emitter = new EventEmitter("P" + i, new LamportClock(), events::add, Clock.systemUTC());
            ZkForkAccess access = new ZkForkAccess(client(6000), emitter, 5, i, new AttributionStrategy.RandomPairStrategy(),
                    new Random(i), mode, 2000);
            Philosopher p = new Philosopher("P" + i, emitter, access, new Random(i), Sleeper.REAL, new Durations(1, 10, 5, 20));
            ps.add(p);
            threads.add(Thread.ofVirtual().start(() -> {
                try {
                    p.runForever();
                } catch (InterruptedException ignored) {
                }
            }));
        }
        await().atMost(Duration.ofSeconds(60)).until(() -> ps.stream().allMatch(p -> p.meals() >= 10));
        threads.forEach(Thread::interrupt);
        assertThat(InvariantChecker.safetyViolations(events)).isEmpty();
    }

    /** Concurrence : 8 clients se disputent un verrou ; jamais deux détenteurs en même temps. */
    @Tag("concurrence")
    @Test
    void jamaisDeuxDetenteursDuMemeVerrou() throws Exception {
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger maxInside = new AtomicInteger();
        CountDownLatch gate = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            InterProcessMutex mutex = new InterProcessMutex(client(6000), "/diner/forks/0");
            threads.add(Thread.ofPlatform().start(() -> {
                try {
                    gate.await();
                    for (int r = 0; r < 10; r++) {
                        mutex.acquire();
                        int now = inside.incrementAndGet();
                        maxInside.accumulateAndGet(now, Math::max);
                        Thread.sleep(2);
                        inside.decrementAndGet();
                        mutex.release();
                    }
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        gate.countDown();
        for (Thread t : threads) {
            t.join();
        }
        assertThat(maxInside.get()).isEqualTo(1);
    }

    /** PANNE : la session du détenteur expire, son znode éphémère disparaît, un autre obtient le verrou. */
    @Test
    void laSessionExpireeLiberelesFourchettesDuPhilosopheEnPanne() throws Exception {
        CuratorFramework a = client(2000);
        CuratorFramework b = client(6000);
        InterProcessMutex lockA = new InterProcessMutex(a, "/diner/forks/3");
        InterProcessMutex lockB = new InterProcessMutex(b, "/diner/forks/3");
        lockA.acquire();
        assertThat(lockB.acquire(300, TimeUnit.MILLISECONDS)).as("tant que A vit, B attend").isFalse();
        KillSession.kill(a.getZookeeperClient().getZooKeeper());      // A « tombe » sans libérer
        assertThat(lockB.acquire(15, TimeUnit.SECONDS)).as("libération automatique par expiration de session").isTrue();
        lockB.release();
    }

    /** Le philosophe détecte la perte de session (piège : croire détenir un verrou perdu) et émet une alerte. */
    @Test
    void laPerteDeSessionEstDetectee() throws Exception {
        List<PhilosopherEvent> events = new CopyOnWriteArrayList<>();
        CuratorFramework c = client(2000);
        EventEmitter emitter = new EventEmitter("P0", new LamportClock(), events::add, Clock.systemUTC());
        ZkForkAccess access = new ZkForkAccess(c, emitter, 5, 0, new AttributionStrategy.RingStrategy(), new Random(1), "ordered", 2000);
        access.acquire();
        assertThat(access.forks()).containsExactly(0, 1);
        long fencing = access.lastFencingToken();
        assertThat(fencing).isGreaterThanOrEqualTo(0);
        KillSession.kill(c.getZookeeperClient().getZooKeeper());
        await().atMost(Duration.ofSeconds(15)).until(() -> events.stream().anyMatch(e ->
                e.type() == fr.projet.philo.commun.EventType.ERROR && e.details().getOrDefault("cause", "").contains("ZooKeeper")));
        access.release();   // ne doit pas lever d'exception : les znodes ont disparu avec la session
    }

    /** Équité : le jeton de clôture (numéro séquentiel) croît strictement à chaque attribution de la fourchette. */
    @Test
    void leJetonDeClotureCroitAChaqueAttribution() throws Exception {
        List<Long> tokens = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            EventEmitter emitter = new EventEmitter("P0", new LamportClock(), e -> { }, Clock.systemUTC());
            ZkForkAccess access = new ZkForkAccess(client(6000), emitter, 5, 0, new AttributionStrategy.RingStrategy(),
                    new Random(1), "ordered", 2000);
            access.acquire();
            tokens.add(access.lastFencingToken());
            access.release();
        }
        assertThat(IntStream.range(1, tokens.size()).allMatch(i -> tokens.get(i) > tokens.get(i - 1))).isTrue();
    }
}
