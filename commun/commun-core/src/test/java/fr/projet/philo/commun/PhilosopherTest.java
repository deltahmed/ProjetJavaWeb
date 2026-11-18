package fr.projet.philo.commun;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PhilosopherTest {

    private final List<PhilosopherEvent> published = new ArrayList<>();
    private final List<Long> sleeps = new ArrayList<>();
    private final List<String> forkLog = new ArrayList<>();

    private final ForkAccess forks = new ForkAccess() {
        public void acquire() { forkLog.add("acquire"); }
        public List<Integer> forks() { return List.of(2, 3); }
        public void release() { forkLog.add("release"); }
    };

    private Philosopher philosopher(Durations d) {
        EventEmitter emitter = new EventEmitter("P2", new LamportClock(), published::add,
                Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC));
        return new Philosopher("P2", emitter, forks, new Random(1), sleeps::add, d);
    }

    @Test
    void unCycleEmetHungryEatingDonePuisRendLesFourchettes() throws Exception {
        philosopher(new Durations(10, 20, 10, 20)).runOneCycle();

        assertThat(published).extracting(PhilosopherEvent::type)
                .containsExactly(EventType.HUNGRY, EventType.EATING, EventType.DONE);
        assertThat(published).extracting(PhilosopherEvent::lamport).containsExactly(1L, 2L, 3L);
        assertThat(published.get(1).forks()).containsExactly(2, 3);
        assertThat(forkLog).containsExactly("acquire", "release");
    }

    @Test
    void lesDureesRestentDansLesBornesEtLAleatoireEstReproductible() throws Exception {
        Philosopher p = philosopher(new Durations(100, 200, 10, 30));
        for (int i = 0; i < 100; i++) {
            p.runOneCycle();
        }
        for (int i = 0; i < sleeps.size(); i++) {
            assertThat(sleeps.get(i)).isBetween(i % 2 == 0 ? 100L : 10L, i % 2 == 0 ? 200L : 30L);
        }
        List<Long> first = new ArrayList<>(sleeps);
        sleeps.clear();
        published.clear();
        Philosopher again = philosopher(new Durations(100, 200, 10, 30)); // même graine
        for (int i = 0; i < 100; i++) {
            again.runOneCycle();
        }
        assertThat(sleeps).isEqualTo(first);
    }

    @Test
    void lesFourchettesSontRenduesMemeSiLeRepasEstInterrompu() {
        Philosopher p = new Philosopher("P2",
                new EventEmitter("P2", new LamportClock(), published::add, Clock.systemUTC()),
                forks, new Random(1), ms -> { if (!forkLog.isEmpty()) throw new InterruptedException(); }, new Durations(1, 1, 1, 1));
        try {
            p.runOneCycle();
        } catch (InterruptedException expected) {
            // interruption pendant le repas
        }
        assertThat(forkLog).containsExactly("acquire", "release");
    }

    @Test
    void doneEstEmisAvantLaLiberation() throws Exception {
        List<String> order = new ArrayList<>();
        ForkAccess spy = new ForkAccess() {
            public void acquire() { order.add("acquire"); }
            public List<Integer> forks() { return List.of(0, 1); }
            public void release() { order.add("release"); }
        };
        EventEmitter emitter = new EventEmitter("P0", new LamportClock(), e -> order.add(e.type().name()), Clock.systemUTC());
        new Philosopher("P0", emitter, spy, new Random(1), ms -> { }, new Durations(1, 1, 1, 1)).runOneCycle();
        assertThat(order).containsExactly("HUNGRY", "acquire", "EATING", "DONE", "release");
    }
}
