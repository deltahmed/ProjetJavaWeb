package fr.projet.philo.etape2.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.monitor.DeadlockDetector;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CyclicBarrier;
import org.junit.jupiter.api.Test;

/**
 * FAILLE 1 — INTERBLOCAGE. Chaque philosophe i prend sa fourchette gauche (i), puis veut la droite (i+1 mod 5).
 * Le {@link CyclicBarrier} force TOUS les philosophes à détenir leur gauche avant qu'aucun ne demande sa droite :
 * l'entrelacement fatal est déterministe, pas dû au hasard.
 * <p>
 * Les 4 conditions de Coffman sont réunies : exclusion mutuelle (une fourchette, un détenteur), détention et attente
 * (on garde la gauche en attendant la droite), pas de préemption (personne ne peut reprendre une fourchette),
 * attente circulaire (P0→P1→P2→P3→P4→P0).
 */
class FailleInterblocageTest {

    @Test
    void cinqPhilosophesPrenantLeurGaucheForment_uneAttenteCirculaire() throws Exception {
        int n = 5;
        NaiveForkTable table = new NaiveForkTable(0);
        CyclicBarrier allHoldLeft = new CyclicBarrier(n);
        boolean[] gotRight = new boolean[n];
        List<Thread> threads = new ArrayList<>();
        // Les 5 gauches sont prises ICI, séquentiellement : la HashMap du superviseur n'est pas thread-safe, et ce test
        // doit constater l'interblocage, pas une écriture perdue (autre faille, voir FailleHashMapTest).
        for (int i = 0; i < n; i++) {
            assertThat(table.acquire(i, "P" + i)).isTrue();
        }
        for (int i = 0; i < n; i++) {
            int me = i;
            threads.add(Thread.ofPlatform().start(() -> {
                String id = "P" + me;
                try {
                    allHoldLeft.await();                                   // tous tiennent leur gauche (voir ci-dessus)
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                gotRight[me] = table.acquire((me + 1) % n, id);            // droite : toujours prise par le voisin
            }));
        }
        for (Thread t : threads) {
            t.join();
        }

        // Personne n'obtient sa droite : plus aucun progrès possible
        assertThat(gotRight).containsOnly(false);
        assertThat(table.snapshot()).hasSize(n);

        // Graphe d'attente : Pi attend le détenteur de la fourchette (i+1) = P(i+1)
        Map<String, String> waitsFor = new TreeMap<>();
        for (int i = 0; i < n; i++) {
            waitsFor.put("P" + i, table.snapshot().get((i + 1) % n));
        }
        assertThat(DeadlockDetector.findCycle(waitsFor)).hasSize(n);
    }
}
