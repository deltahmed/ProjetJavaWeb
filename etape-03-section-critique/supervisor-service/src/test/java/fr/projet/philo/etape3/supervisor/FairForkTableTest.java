package fr.projet.philo.etape3.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Équité : un philosophe refusé garde sa place ; un philosophe disparu finit par être oublié. */
class FairForkTableTest {

    @Test
    void lePlusAncienEnAttenteEstServiPremierMemeSiUnAutrePeutPasserLeSien() {
        FairForkTable table = new FairForkTable(5, 5000, Clock.systemUTC());
        table.acquirePair("P1");                          // détient 1 et 2
        assertThat(table.acquirePair("P0")).isFalse();    // P0 (0,1) attend : il entre dans la file
        table.releasePair("P1");                          // 1 et 2 libres
        // P4 (4,0) pourrait passer (4 et 0 libres) mais P0, arrivé avant, réclame la fourchette 0 : P4 est refusé
        assertThat(table.acquirePair("P4")).isFalse();
        assertThat(table.acquirePair("P0")).isTrue();     // P0 passe d'abord
        assertThat(table.waitingQueue()).containsExactly("P4");
        table.releasePair("P0");
        assertThat(table.acquirePair("P4")).isTrue();
        table.checkInvariants();
    }

    @Test
    void unAttendantDisparuEstOublieApresLeTtl() {
        MutableClock clock = new MutableClock();
        FairForkTable table = new FairForkTable(5, 1000, clock);
        table.acquirePair("P1");
        table.acquirePair("P0");                          // P0 en file
        clock.advance(2000);                              // P0 ne revient plus (panne)
        table.releasePair("P1");
        assertThat(table.acquirePair("P4")).isTrue();     // P0 oublié : P4 n'est plus bloqué
    }

    /** Horloge pilotée par le test : aucune vraie attente. */
    private static final class MutableClock extends Clock {
        private long millis = 1_000_000;

        void advance(long ms) {
            millis += ms;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }
}
