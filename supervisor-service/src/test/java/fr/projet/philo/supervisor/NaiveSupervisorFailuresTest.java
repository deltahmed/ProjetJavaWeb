package fr.projet.philo.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ÉTAPE 2 : recensement des failles du superviseur naïf.
 * <b>Chaque test PASSE quand la faille est reproduite.</b> Ce n'est pas un test de bon fonctionnement :
 * c'est la preuve exécutable qu'un défaut existe. La correction est l'objet des étapes suivantes.
 */
class NaiveSupervisorFailuresTest {

    @Test
    @DisplayName("FAILLE 1 - course check-then-act : la même fourchette est attribuée à deux philosophes")
    void memeFourchetteAttribueeDeuxFois() throws Exception {
        NaiveForkSupervisor sup = new NaiveForkSupervisor(5, 100); // fenêtre de 100 ms entre vérifier et écrire
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> a = pool.submit(() -> { start.await(); return sup.acquire(0, 1); });
        Future<Boolean> b = pool.submit(() -> { start.await(); return sup.acquire(0, 2); });
        start.countDown();

        assertThat(a.get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(b.get(5, TimeUnit.SECONDS)).isTrue(); // VIOLATION de l'exclusion mutuelle
        pool.shutdownNow();
    }

    @Test
    @DisplayName("FAILLE 2 - interblocage : chacun tient sa fourchette gauche et attend la droite, pour toujours")
    void interblocageCirculaire() throws Exception {
        int n = 5;
        NaiveForkSupervisor sup = new NaiveForkSupervisor(n, 0);
        CyclicBarrier allHoldFirst = new CyclicBarrier(n);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        AtomicInteger ate = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int p = i;
            futures.add(pool.submit(() -> {
                sup.acquire(p, p);                    // fourchette gauche
                allHoldFirst.await();                 // tous la tiennent maintenant
                boolean got = false;
                long deadline = System.currentTimeMillis() + 1000;
                while (!got && System.currentTimeMillis() < deadline) { // sonde la droite pendant 1 s
                    got = sup.acquire((p + 1) % n, p);
                    Thread.sleep(10);
                }
                if (got) {
                    ate.incrementAndGet();
                }
                return null;
            }));
        }
        for (Future<?> f : futures) {
            f.get(5, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertThat(ate.get()).as("personne n'a pu manger").isZero();
        assertThat(sup.owners()).as("toutes les fourchettes sont tenues").doesNotContain(ForkSupervisor.FREE);
    }

    @Test
    @DisplayName("FAILLE 3 - un non-propriétaire peut libérer la fourchette d'un autre")
    void liberationParUnNonProprietaire() {
        NaiveForkSupervisor sup = new NaiveForkSupervisor(5, 0);
        sup.acquire(0, 1);
        sup.release(0, 2); // P2 libère la fourchette de P1
        assertThat(sup.isAvailable(0)).isTrue();
    }

    @Test
    @DisplayName("FAILLE 4 - pas de délai de garde : un philosophe qui plante garde sa fourchette à jamais")
    void fourchettePerdueSiLeClientDisparait() {
        NaiveForkSupervisor sup = new NaiveForkSupervisor(5, 0);
        sup.acquire(3, 1);
        // P1 « plante » : aucun release. Rien dans le superviseur ne la rendra jamais.
        assertThat(sup.acquire(3, 2)).isFalse();
        assertThat(sup.isAvailable(3)).isFalse();
    }

    @Test
    @DisplayName("FAILLE 5 (§3.1) - demande de paire sans verrou : deux philosophes obtiennent la fourchette commune")
    void pairesSansVerrouSeChevauchent() throws Exception {
        NaiveForkSupervisor sup = new NaiveForkSupervisor(5, 100);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> a = pool.submit(() -> { start.await(); return sup.acquirePair(1, 1, 2); });
        Future<Boolean> b = pool.submit(() -> { start.await(); return sup.acquirePair(2, 2, 3); });
        start.countDown();

        assertThat(a.get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(b.get(5, TimeUnit.SECONDS)).isTrue(); // la fourchette 2 est « à » P1 et P2
        pool.shutdownNow();
    }
}
