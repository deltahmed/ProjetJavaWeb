package fr.projet.philo.etape2.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/**
 * FAILLE 2 — TOCTOU (time-of-check to time-of-use). Plusieurs threads demandent la MÊME fourchette ensemble.
 * Chacun voit « libre » avant que l'un d'eux n'ait écrit : plusieurs reçoivent « attribuée ».
 * La fenêtre de course (20 ms) rend l'entrelacement fiable ; sans elle la faille existe mais se manifeste rarement.
 * FAILLE 3 — libération par un non-détenteur, FAILLE 5 — fourchette perdue si le détenteur tombe.
 */
class FailleCourseTest {

    @RepeatedTest(5)
    void plusieursPhilosophesObtiennentLaMemeFourchette() throws Exception {
        int contenders = 8;
        NaiveForkTable table = new NaiveForkTable(20);
        CountDownLatch gate = new CountDownLatch(1);   // porte de départ : tous partent en même temps
        AtomicInteger granted = new AtomicInteger();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            String id = "P" + i;
            threads.add(Thread.ofPlatform().start(() -> {
                try {
                    gate.await();
                } catch (InterruptedException e) {
                    return;
                }
                if (table.acquire(0, id)) {
                    granted.incrementAndGet();
                }
            }));
        }
        gate.countDown();
        for (Thread t : threads) {
            t.join();
        }
        // VIOLATION D'EXCLUSION MUTUELLE : une fourchette attribuée à plusieurs philosophes
        assertThat(granted.get()).isGreaterThan(1);
    }

    @Test
    void unNonDetenteurPeutLibererLaFourchetteDunAutre() {
        NaiveForkTable table = new NaiveForkTable(0);
        table.acquire(3, "P3");
        table.release(3, "P0");                 // P0 ne la détient pas, et personne ne le vérifie
        assertThat(table.isAvailable(3)).isTrue();
        assertThat(table.acquire(3, "P0")).isTrue(); // vol : P0 la prend aussitôt
    }

    @Test
    void uneFourchetteDunPhilosopheEnPanneEstPerduePourToujours() {
        NaiveForkTable table = new NaiveForkTable(0);
        table.acquire(2, "P2");                 // P2 « tombe » ici : il ne libérera jamais
        // Aucun bail, aucun délai : quoi qu'on attende, la fourchette reste attribuée
        for (int essai = 0; essai < 1000; essai++) {
            assertThat(table.acquire(2, "P1")).isFalse();
        }
        assertThat(table.snapshot()).containsEntry(2, "P2");
    }
}
