package fr.projet.philo.commun;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.commun.VectorClock.Order;
import java.util.Map;
import org.junit.jupiter.api.Test;

class VectorClockTest {

    @Test
    void evenementsIndependantsSontConcurrents() {
        VectorClock a = new VectorClock();
        VectorClock b = new VectorClock();
        Map<String, Long> va = a.tick("A");
        Map<String, Long> vb = b.tick("B");
        assertThat(VectorClock.compare(va, vb)).isEqualTo(Order.CONCURRENT); // ce que Lamport ne sait pas dire
    }

    @Test
    void envoiPrecedeReception() {
        VectorClock a = new VectorClock();
        VectorClock b = new VectorClock();
        Map<String, Long> envoi = a.tick("A");
        Map<String, Long> reception = b.onReceive("B", envoi);
        assertThat(VectorClock.compare(envoi, reception)).isEqualTo(Order.BEFORE);
        assertThat(VectorClock.compare(reception, envoi)).isEqualTo(Order.AFTER);
    }

    @Test
    void egaux() {
        assertThat(VectorClock.compare(Map.of("A", 1L), Map.of("A", 1L))).isEqualTo(Order.EQUAL);
        assertThat(VectorClock.compare(Map.of(), Map.of("A", 0L))).isEqualTo(Order.EQUAL);
    }
}
