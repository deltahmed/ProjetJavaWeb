package fr.projet.philo.etape2.supervisor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;

/**
 * FAILLE 7 — {@link HashMap} non thread-safe. Des écritures concurrentes sur des CLÉS DIFFÉRENTES peuvent se perdre
 * (redimensionnement concurrent, écritures non visibles) : aucune relation <i>happens-before</i> n'existe entre les threads.
 * <p>
 * Cette faille est NON DÉTERMINISTE : elle dépend de l'entrelacement, du JIT et du nombre de cœurs. Le test tente
 * plusieurs fois ; s'il l'observe il le CONSTATE (assertion), sinon il est ignoré (assumption) avec ce message —
 * l'absence de manifestation ne prouve JAMAIS l'absence de bogue.
 */
class FailleHashMapTest {

    @Test
    void desEcrituresConcurrentesSePerdentSouvent() throws Exception {
        boolean observed = false;
        for (int essai = 0; essai < 50 && !observed; essai++) {
            Map<Integer, String> map = new HashMap<>();
            int threads = 8;
            int perThread = 2000;
            CountDownLatch gate = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                int base = t * perThread;
                ts.add(Thread.ofPlatform().daemon().start(() -> {
                    try {
                        gate.await();
                    } catch (InterruptedException e) {
                        return;
                    }
                    for (int i = 0; i < perThread; i++) {
                        map.put(base + i, "x");
                    }
                }));
            }
            gate.countDown();
            boolean hung = false;
            for (Thread t : ts) {
                t.join(3000);
                hung |= t.isAlive();     // thread bloqué dans la HashMap corrompue : variante FATALE de la même faille
            }
            observed = hung || map.size() != threads * perThread;
            if (hung) {
                break;                   // threads daemon : sans effet sur la suite des tests
            }
            if (observed) {
                assertThat(map.size()).isLessThan(threads * perThread);   // écritures perdues : faille constatée
            }
        }
        assumeTrue(observed, "Faille non observée sur cette exécution (non déterministe) : ce n'est pas une preuve d'absence");
    }
}
