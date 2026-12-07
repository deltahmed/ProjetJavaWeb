package fr.projet.philo.etape4;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.PhilosopherEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TraceAnalyzerTest {

    private static PhilosopherEvent e(String p, EventType t, long lamport, long ms, int... forks) {
        return new PhilosopherEvent(p, t, lamport, Map.of(p, lamport), Instant.ofEpochMilli(ms),
                java.util.Arrays.stream(forks).boxed().toList(), Map.of());
    }

    @Test
    void traceSaineAucuneViolationEtMetriques() {
        var report = TraceAnalyzer.analyze(List.of(
                e("P0", EventType.HUNGRY, 1, 0), e("P0", EventType.EATING, 2, 100, 0, 1), e("P0", EventType.DONE, 3, 200, 0, 1),
                e("P1", EventType.HUNGRY, 1, 50), e("P1", EventType.EATING, 2, 300, 1, 2), e("P1", EventType.DONE, 3, 400, 1, 2)));
        assertThat(report.violations()).isZero();
        assertThat(report.meals()).containsEntry("P0", 1L).containsEntry("P1", 1L);
        assertThat(report.maxWaitMs()).isEqualTo(250);
        assertThat(report.jain()).isEqualTo(1.0);
    }

    @Test
    void detecteDeuxPhilosophesSurLaMemeFourchette() {
        var report = TraceAnalyzer.analyze(List.of(
                e("P0", EventType.EATING, 1, 0, 0, 1), e("P1", EventType.EATING, 1, 50, 1, 2),
                e("P0", EventType.DONE, 2, 200, 0, 1), e("P1", EventType.DONE, 2, 250, 1, 2)));
        assertThat(report.violations()).isEqualTo(1);
        assertThat(report.violationDetails().get(0)).contains("fourchette 1");
    }
}
