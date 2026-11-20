package fr.projet.philo.commun;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class LamportClockTest {

    @Test
    void tickIncrementeDeUn() {
        LamportClock clock = new LamportClock();
        assertThat(clock.tick()).isEqualTo(1);
        assertThat(clock.tick()).isEqualTo(2);
    }

    @Test
    void onReceiveSuitLaRegleMaxPlusUn() {
        LamportClock clock = new LamportClock();
        clock.tick();
        assertThat(clock.onReceive(10)).isEqualTo(11); // reçu plus grand : on saute
        assertThat(clock.onReceive(3)).isEqualTo(12);  // reçu plus petit : simple incrément
    }

    @Test
    void causaliteEnvoiReceptionRespectee() {
        LamportClock emetteur = new LamportClock();
        LamportClock recepteur = new LamportClock();
        for (int i = 0; i < 5; i++) {
            recepteur.tick();
        }
        long envoi = emetteur.onSend();
        assertThat(recepteur.onReceive(envoi)).isGreaterThan(envoi);
    }

    @Test
    void lamportNeDetectePasLaConcurrence() {
        // Deux processus indépendants : a=1 chez A, b=2 chez B. L(a) < L(b) alors qu'ils sont concurrents.
        LamportClock a = new LamportClock();
        LamportClock b = new LamportClock();
        long la = a.tick();
        b.tick();
        long lb = b.tick();
        assertThat(la).isLessThan(lb); // et pourtant aucun lien causal : voir VectorClockTest
    }

    @Test
    void ticksConcurrentsSansDoublon() throws Exception {
        LamportClock clock = new LamportClock();
        Set<Long> seen = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 8; i++) {
            pool.submit(() -> {
                for (int j = 0; j < 1000; j++) {
                    seen.add(clock.tick());
                }
            });
        }
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        assertThat(seen).hasSize(8000);
    }

    @org.junit.jupiter.api.Test
    void advanceToNeReculeJamaisEtNAjoutePasUn() {
        LamportClock clock = new LamportClock();
        clock.advanceTo(10);
        assertThat(clock.current()).isEqualTo(10);
        clock.advanceTo(4);
        assertThat(clock.current()).isEqualTo(10);
    }
}
