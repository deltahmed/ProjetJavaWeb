package fr.projet.philo.etape3.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.RepeatedTest;

/**
 * CONCURRENCE (étape 3) : 200 threads (40 par philosophe) demandent leur paire en même temps, derrière une porte de
 * départ. Dans un anneau de 5, deux philosophes voisins partagent une fourchette : ils ne doivent JAMAIS être servis
 * tous les deux. {@code sans-verrou} : on constate la violation. {@code avec-verrou} : jamais, et les invariants de la
 * table tiennent après chaque exécution.
 */
@Tag("concurrence")
class PairCourseConcurrencyTest {

    private static final int N = 5;
    private static final int THREADS_PER_PHILOSOPHER = 40;

    /** Lance les 200 demandes simultanées ; renvoie les philosophes servis. */
    private static Set<String> burst(ForkTable table) throws InterruptedException {
        CountDownLatch gate = new CountDownLatch(1);
        Set<String> granted = ConcurrentHashMap.newKeySet();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < N * THREADS_PER_PHILOSOPHER; i++) {
            String id = "P" + (i % N);
            threads.add(Thread.ofPlatform().start(() -> {
                try {
                    gate.await();
                } catch (InterruptedException e) {
                    return;
                }
                if (table.acquirePair(id)) {
                    granted.add(id);
                }
            }));
        }
        gate.countDown();
        for (Thread t : threads) {
            t.join();
        }
        return granted;
    }

    /** Violation = deux philosophes voisins (qui partagent une fourchette) tous deux servis. */
    static boolean violated(Set<String> granted) {
        for (String a : granted) {
            for (String b : granted) {
                int ia = ForkTable.indexOf(a);
                int ib = ForkTable.indexOf(b);
                if (!a.equals(b) && ((ia + 1) % N == ib || (ib + 1) % N == ia)) {
                    return true;
                }
            }
        }
        return false;
    }

    @RepeatedTest(20)
    void sansVerrouLaViolationSeProduit() throws Exception {
        UnsafeForkTable table = new UnsafeForkTable(N, 10);
        assertThat(violated(burst(table))).as("deux voisins servis ensemble (faille constatée)").isTrue();
    }

    @RepeatedTest(200)
    void avecVerrouLaViolationNeSeProduitJamais() throws Exception {
        LockedForkTable table = new LockedForkTable(N, 1, 5000);
        Set<String> granted = burst(table);
        assertThat(violated(granted)).isFalse();
        assertThat(granted).hasSizeBetween(1, 2);
        table.checkInvariants();
    }

    @RepeatedTest(50)
    void avecVerrouEquitableLaViolationNeSeProduitJamais() throws Exception {
        FairForkTable table = new FairForkTable(N, 5000, java.time.Clock.systemUTC());
        Set<String> granted = burst(table);
        assertThat(violated(granted)).isFalse();
        table.checkInvariants();
    }

    /**
     * Limite du verrou : DEUX répliques du superviseur = deux tables = deux verrous indépendants. Un philosophe sur chaque
     * réplique : deux voisins sont servis. {@code synchronized} ou {@code ReentrantLock} n'excluent que dans la JVM.
     */
    @RepeatedTest(5)
    void deuxReplicasAvecVerrouViolentQuandMemeLeVerrouExiste() {
        LockedForkTable replicaA = new LockedForkTable(N, 0, 1000);
        LockedForkTable replicaB = new LockedForkTable(N, 0, 1000);
        boolean p0 = replicaA.acquirePair("P0");   // fourchettes 0 et 1 sur A
        boolean p1 = replicaB.acquirePair("P1");   // fourchettes 1 et 2 sur B : la 1 est « libre » pour B
        assertThat(p0 && p1).as("la fourchette 1 est attribuée deux fois").isTrue();
    }
}
