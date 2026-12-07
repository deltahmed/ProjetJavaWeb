package fr.projet.philo.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.PhilosopherEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EventStoreTest {

    private static PhilosopherEvent ev(String p, EventType t, long lamport) {
        return new PhilosopherEvent(p, t, lamport, Map.of(), Instant.now(), List.of(), Map.of());
    }

    @Test
    void historiqueTrieParLamportPuisId() {
        EventStore store = new EventStore(100);
        store.add(ev("P2", EventType.HUNGRY, 1));
        store.add(ev("P1", EventType.EATING, 2));
        store.add(ev("P1", EventType.HUNGRY, 1));
        assertThat(store.history()).extracting(e -> e.philosopherId() + ":" + e.lamport())
                .containsExactly("P1:1", "P2:1", "P1:2");
    }

    @Test
    void doublonIgnore() {
        EventStore store = new EventStore(100);
        PhilosopherEvent event = ev("P1", EventType.HUNGRY, 1);
        assertThat(store.add(event)).isTrue();
        assertThat(store.add(event)).isFalse();       // un envoi retenté retransmet exactement le même événement
        assertThat(store.history()).hasSize(1);
    }

    @Test
    void philosopheRedemarreNEstPasPrisPourUnDoublon() {
        EventStore store = new EventStore(100);
        Instant before = Instant.parse("2026-01-01T10:00:00Z");
        assertThat(store.add(new PhilosopherEvent("P1", EventType.HUNGRY, 1, Map.of(), before, List.of(), Map.of()))).isTrue();
        assertThat(store.add(new PhilosopherEvent("P1", EventType.HUNGRY, 1, Map.of(), before.plusSeconds(30), List.of(),
                Map.of()))).isTrue();
    }

    @Test
    void memoireBornee() {
        EventStore store = new EventStore(3);
        for (int i = 1; i <= 5; i++) {
            store.add(ev("P1", EventType.HUNGRY, i));
        }
        assertThat(store.history()).extracting(PhilosopherEvent::lamport).containsExactly(3L, 4L, 5L);
    }

    @Test
    void accesConcurrentsSansPerte() throws Exception {
        EventStore store = new EventStore(100000);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(8)) {
            for (int t = 0; t < 8; t++) {
                int id = t;
                pool.submit(() -> {
                    for (int i = 1; i <= 500; i++) {
                        store.add(ev("P" + id, EventType.HUNGRY, i));
                    }
                });
            }
        }
        assertThat(store.history()).hasSize(4000);
    }
}
