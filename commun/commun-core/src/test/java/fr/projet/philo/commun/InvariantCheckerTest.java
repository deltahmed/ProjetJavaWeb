package fr.projet.philo.commun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InvariantCheckerTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private long lamport;

    private PhilosopherEvent ev(String p, EventType t, long ms, Integer... forks) {
        return new PhilosopherEvent(p, t, ++lamport, Map.of(), T0.plusMillis(ms), List.of(forks), Map.of());
    }

    @Test
    void chevauchementSurUneFourchetteEstUneViolation() {
        List<PhilosopherEvent> trace = new ArrayList<>(List.of(
                ev("P0", EventType.EATING, 0, 0, 1), ev("P1", EventType.EATING, 100, 1, 2),
                ev("P0", EventType.DONE, 500, 0, 1), ev("P1", EventType.DONE, 600, 1, 2)));
        var violations = InvariantChecker.safetyViolations(trace);
        assertThat(violations).hasSize(1);
        assertThat(violations.get(0).fork()).isEqualTo(1);
    }

    @Test
    void repasSuccessifsOuSansFourchetteCommuneNeSontPasDesViolations() {
        List<PhilosopherEvent> trace = List.of(
                ev("P0", EventType.EATING, 0, 0, 1), ev("P2", EventType.EATING, 50, 3, 4), // pas de fourchette commune
                ev("P0", EventType.DONE, 100, 0, 1), ev("P1", EventType.EATING, 100, 1, 2), // successifs sur F1
                ev("P2", EventType.DONE, 200, 3, 4), ev("P1", EventType.DONE, 300, 1, 2));
        assertThat(InvariantChecker.safetyViolations(trace)).isEmpty();
    }

    @Test
    void unRepasEnCoursResteOuvertEtPeutEntrerEnConflit() {
        List<PhilosopherEvent> trace = List.of(
                ev("P0", EventType.EATING, 0, 0, 1), ev("P1", EventType.EATING, 10, 1, 2));
        assertThat(InvariantChecker.safetyViolations(trace)).hasSize(1);
    }

    @Test
    void mealsEtTempsDAttente() {
        List<PhilosopherEvent> trace = List.of(
                ev("P0", EventType.HUNGRY, 0), ev("P0", EventType.EATING, 300, 0, 1), ev("P0", EventType.DONE, 400, 0, 1),
                ev("P1", EventType.HUNGRY, 0), ev("P1", EventType.EATING, 100, 1, 2), ev("P1", EventType.DONE, 200, 1, 2));
        assertThat(InvariantChecker.meals(trace)).containsEntry("P0", 1L).containsEntry("P1", 1L);
        assertThat(InvariantChecker.waitTimes(trace).get("P0").get(0).toMillis()).isEqualTo(300);
    }

    @Test
    void indiceDeJain() {
        assertThat(InvariantChecker.jainIndex(List.of(10, 10, 10, 10))).isCloseTo(1.0, within(1e-9));
        assertThat(InvariantChecker.jainIndex(List.of(40, 0, 0, 0))).isCloseTo(0.25, within(1e-9)); // 1/n
        assertThat(InvariantChecker.jainIndex(List.of())).isEqualTo(1.0);
    }
}
