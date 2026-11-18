package fr.projet.philo.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ÉTAPE 3.2 : les mêmes scénarios, avec verrou : les failles de course ont disparu. */
class LockedSupervisorTest {

    @Test
    @DisplayName("une seule des deux demandes simultanées d'une même fourchette réussit")
    void courseSurUneFourchette() throws Exception {
        LockedForkSupervisor sup = new LockedForkSupervisor(5, 100);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> a = pool.submit(() -> { start.await(); return sup.acquire(0, 1); });
        Future<Boolean> b = pool.submit(() -> { start.await(); return sup.acquire(0, 2); });
        start.countDown();

        assertThat(List.of(a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
        pool.shutdownNow();
    }

    @Test
    @DisplayName("deux paires qui se chevauchent : une seule est attribuée")
    void pairesQuiSeChevauchent() throws Exception {
        LockedForkSupervisor sup = new LockedForkSupervisor(5, 100);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> a = pool.submit(() -> { start.await(); return sup.acquirePair(1, 1, 2); });
        Future<Boolean> b = pool.submit(() -> { start.await(); return sup.acquirePair(2, 2, 3); });
        start.countDown();

        assertThat(List.of(a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
        // tout ou rien : la paire perdante n'a RIEN réservé
        assertThat(sup.owners().stream().filter(o -> o != ForkSupervisor.FREE)).hasSize(2);
        pool.shutdownNow();
    }

    @Test
    @DisplayName("charge : 5 philosophes x 50 repas, jamais deux propriétaires d'une même fourchette, et tous finissent")
    void chargeSansViolationNiInterblocage() throws Exception {
        int n = 5;
        LockedForkSupervisor sup = new LockedForkSupervisor(n, 0);
        AtomicInteger[] users = new AtomicInteger[n];
        for (int i = 0; i < n; i++) {
            users[i] = new AtomicInteger();
        }
        AtomicInteger violations = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(n);
        List<Future<Integer>> meals = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int p = i;
            int a = p, b = (p + 1) % n;
            meals.add(pool.submit(() -> {
                int eaten = 0;
                while (eaten < 50) {
                    if (sup.acquirePair(p, a, b)) {
                        if (users[a].incrementAndGet() != 1 || users[b].incrementAndGet() != 1) {
                            violations.incrementAndGet();
                        }
                        Thread.sleep(1);
                        users[a].decrementAndGet();
                        users[b].decrementAndGet();
                        sup.releasePair(p, a, b);
                        eaten++;
                    } else {
                        Thread.sleep(1);
                    }
                }
                return eaten;
            }));
        }
        for (Future<Integer> f : meals) {
            assertThat(f.get(20, TimeUnit.SECONDS)).isEqualTo(50);
        }
        pool.shutdownNow();
        assertThat(violations.get()).isZero();
        assertThat(sup.owners()).containsOnly(ForkSupervisor.FREE);
    }

    @Test
    @DisplayName("seul le propriétaire peut libérer")
    void liberationParNonProprietaireIgnoree() {
        LockedForkSupervisor sup = new LockedForkSupervisor(5, 0);
        sup.acquire(0, 1);
        sup.release(0, 2);
        assertThat(sup.isAvailable(0)).isFalse();
        sup.release(0, 1);
        assertThat(sup.isAvailable(0)).isTrue();
    }
}
