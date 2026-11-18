package fr.projet.philo.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.PhilosopherEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ViewBuilderTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private final Map<String, Long> lamports = new java.util.HashMap<>();

    private PhilosopherEvent ev(String p, EventType t, long ms, Map<String, String> details, Integer... forks) {
        long l = lamports.merge(p, 1L, Long::sum);
        return new PhilosopherEvent(p, t, l, Map.of(), T0.plusMillis(ms), List.of(forks), details);
    }

    private PhilosopherEvent ev(String p, EventType t, long ms, Integer... forks) {
        return ev(p, t, ms, Map.of(), forks);
    }

    private View build(List<PhilosopherEvent> events) {
        return ViewBuilder.build(events, "test", "", T0.plusSeconds(10).toEpochMilli(), List.of());
    }

    @Test
    void etatDeChaquePhilosopheSuitSonDernierEvenement() {
        View v = build(List.of(ev("P0", EventType.HUNGRY, 0), ev("P0", EventType.EATING, 10, 0, 1),
                ev("P1", EventType.HUNGRY, 5), ev("P2", EventType.HUNGRY, 6), ev("P2", EventType.EATING, 20, 2, 3),
                ev("P2", EventType.DONE, 30, 2, 3)));
        assertThat(v.philosophers()).extracting(View.PhilosopherView::state).containsExactly("EATING", "HUNGRY", "THINKING");
        assertThat(v.stats().meals()).isEqualTo(1);
    }

    @Test
    void detenteurDesFourchettesVientDesEvenementsDeFourchette() {
        View v = build(List.of(ev("P0", EventType.EATING, 0, 0, 1), ev("P2", EventType.FORK_ACQUIRED, 5, 3)));
        assertThat(v.forks()).extracting(View.ForkView::holder).containsExactly("P0", "P0", null, "P2");
    }

    @Test
    void interblocageDetecteDansLeGrapheDAttente() {
        // 3 philosophes : chacun tient sa fourchette i et demande i+1
        List<PhilosopherEvent> events = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            String p = "P" + i;
            events.add(ev(p, EventType.HUNGRY, i));
            events.add(ev(p, EventType.FORK_ACQUIRED, 10 + i, i));
        }
        for (int i = 0; i < 3; i++) {
            events.add(ev("P" + i, EventType.FORK_REQUESTED, 20 + i, (i + 1) % 3));
        }
        Map<String, String> waits = ViewBuilder.waitsFor(events);
        assertThat(waits).containsEntry("P0", "P1").containsEntry("P1", "P2").containsEntry("P2", "P0");
        assertThat(DeadlockDetector.findCycle(waits)).hasSize(3);
    }

    @Test
    void pasDInterblocageQuandLaFourchetteSeLibere() {
        List<PhilosopherEvent> events = List.of(
                ev("P0", EventType.FORK_ACQUIRED, 0, 0), ev("P1", EventType.FORK_REQUESTED, 5, 0),
                ev("P0", EventType.FORK_RELEASED, 10, 0));
        assertThat(ViewBuilder.waitsFor(events)).isEmpty();
    }

    @Test
    void alerteDeSurete() {
        View v = build(List.of(ev("P0", EventType.EATING, 0, 0, 1), ev("P1", EventType.EATING, 10, 1, 2)));
        assertThat(v.alerts()).extracting(View.Alert::type).containsExactly("SAFETY");
    }

    @Test
    void alerteDInterblocageSeulementSiLeCycleEstPersistant() {
        View v = ViewBuilder.build(List.of(), "t", "", 0, List.of("P0", "P1"));
        assertThat(v.alerts()).extracting(View.Alert::type).containsExactly("DEADLOCK");
    }

    @Test
    void jetonLaPlusRecentParVersion() {
        View v = build(List.of(
                ev("P0", EventType.TOKEN_SENT, 0, Map.of("version", "1", "to", "P1"), 1),
                ev("P1", EventType.TOKEN_RECEIVED, 5, Map.of("version", "1"), 1),
                ev("P1", EventType.TOKEN_SENT, 10, Map.of("version", "2", "to", "P2"), 1)));
        assertThat(v.tokens()).hasSize(1);
        assertThat(v.tokens().get(0).version()).isEqualTo(2);
        assertThat(v.tokens().get(0).state()).isEqualTo("TRANSIT");
        assertThat(v.tokens().get(0).holder()).isEqualTo("P2");
    }

    @Test
    void frisePourChaqueEtat() {
        View v = build(List.of(ev("P0", EventType.HUNGRY, 1000), ev("P0", EventType.EATING, 3000, 0, 1),
                ev("P0", EventType.DONE, 4000, 0, 1)));
        assertThat(v.timeline().get("P0")).extracting(View.Segment::state).containsExactly("HUNGRY", "EATING", "THINKING");
    }

    @Test
    void messagesParRepas() {
        View v = build(List.of(ev("P0", EventType.REQUEST_BROADCAST, 0, Map.of("messages", "4"), 0, 1),
                ev("P0", EventType.TOKEN_SENT, 1, Map.of("version", "1", "to", "P1"), 0),
                ev("P0", EventType.EATING, 2, 0, 1), ev("P0", EventType.DONE, 3, 0, 1)));
        assertThat(v.stats().messagesPerMeal()).isEqualTo(5.0);
    }
}
