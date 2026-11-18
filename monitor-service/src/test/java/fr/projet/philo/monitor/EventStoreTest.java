package fr.projet.philo.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.common.EventType;
import fr.projet.philo.common.PhilosopherEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventStoreTest {

    private static PhilosopherEvent ev(int id, EventType t, long lamport) {
        return new PhilosopherEvent(id, t, lamport, Instant.now());
    }

    @Test
    void historiqueTrieParLamportPuisParId() {
        EventStore store = new EventStore();
        store.add(ev(2, EventType.HUNGRY, 1));
        store.add(ev(1, EventType.EATING, 2));
        store.add(ev(1, EventType.HUNGRY, 1));

        List<PhilosopherEvent> h = store.history();
        assertThat(h).extracting(PhilosopherEvent::lamport).containsExactly(1L, 1L, 2L);
        assertThat(h).extracting(PhilosopherEvent::philosopherId).containsExactly(1, 2, 1);
    }

    @Test
    void doublonIgnore() {
        EventStore store = new EventStore();
        assertThat(store.add(ev(1, EventType.HUNGRY, 1))).isTrue();
        assertThat(store.add(ev(1, EventType.HUNGRY, 1))).isFalse();
        assertThat(store.history()).hasSize(1);
    }

    @Test
    void etatCourantVientDuPlusGrandLamportMemeSiArriveeDansLeDesordre() {
        EventStore store = new EventStore();
        store.add(ev(1, EventType.EATING, 2)); // arrive avant HUNGRY (réseau)
        store.add(ev(1, EventType.HUNGRY, 1));
        assertThat(store.states().get(1).state()).isEqualTo("EATING");
        store.add(ev(1, EventType.DONE, 3));
        assertThat(store.states().get(1).state()).isEqualTo("THINKING");
    }
}
