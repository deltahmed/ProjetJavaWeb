package fr.projet.philo.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class LamportClockTest {

    @Test
    void commenceAZeroEtTickIncrementeDeUn() {
        LamportClock clock = new LamportClock();
        assertThat(clock.current()).isZero();
        assertThat(clock.tick()).isEqualTo(1);
        assertThat(clock.tick()).isEqualTo(2);
        assertThat(clock.current()).isEqualTo(2);
    }

    @Test
    void ticksConcurrentsNeProduisentJamaisDeValeurDupliquee() throws Exception {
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
        assertThat(clock.current()).isEqualTo(8000);
    }

    @Test
    void updateSuitLaRegleMaxPlusUn() {
        LamportClock clock = new LamportClock();
        clock.tick();                                   // local = 1
        assertThat(clock.update(10)).isEqualTo(11);     // reçu plus grand : on saute au-delà
        assertThat(clock.update(3)).isEqualTo(12);      // reçu plus petit : simple incrément
    }

    @Test
    void unEvenementApresReceptionEstPosterieurALEmission() {
        LamportClock emetteur = new LamportClock();
        LamportClock recepteur = new LamportClock();
        for (int i = 0; i < 5; i++) {
            recepteur.tick();
        }
        long envoi = emetteur.tick();                   // 1
        long reception = recepteur.update(envoi);       // 6
        assertThat(reception).isGreaterThan(envoi);     // causalité : envoi -> réception
    }
}
