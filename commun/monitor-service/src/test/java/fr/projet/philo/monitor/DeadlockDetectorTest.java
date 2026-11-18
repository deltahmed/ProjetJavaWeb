package fr.projet.philo.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DeadlockDetectorTest {

    @Test
    void cycleDeCinqPhilosophes() {
        Map<String, String> waits = Map.of("P0", "P1", "P1", "P2", "P2", "P3", "P3", "P4", "P4", "P0");
        assertThat(DeadlockDetector.findCycle(waits)).containsExactlyInAnyOrder("P0", "P1", "P2", "P3", "P4");
    }

    @Test
    void chaineSansCycleN_estPasUnInterblocage() {
        assertThat(DeadlockDetector.findCycle(Map.of("P0", "P1", "P1", "P2"))).isEmpty();
    }

    @Test
    void cycleDeDeuxAvecUneQueue() {
        Map<String, String> waits = Map.of("P0", "P1", "P1", "P2", "P2", "P1");
        assertThat(DeadlockDetector.findCycle(waits)).containsExactlyInAnyOrder("P1", "P2");
    }

    @Test
    void grapheVide() {
        assertThat(DeadlockDetector.findCycle(Map.of())).isEmpty();
    }
}
