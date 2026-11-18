package fr.projet.philo.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

import fr.projet.philo.common.EventType;
import fr.projet.philo.common.PhilosopherEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PhilosopherTest {

    @Test
    void unCycleEmetHungryEatingDoneAvecHorlogeStrictementCroissante() throws Exception {
        EventSink sink = mock(EventSink.class);
        Philosopher p = new Philosopher(7, sink, new Random(1), ms -> { }, 100, 100);

        p.runOneCycle();

        ArgumentCaptor<PhilosopherEvent> captor = ArgumentCaptor.forClass(PhilosopherEvent.class);
        verify(sink, times(3)).send(captor.capture());
        List<PhilosopherEvent> events = captor.getAllValues();
        assertThat(events).extracting(PhilosopherEvent::type)
                .containsExactly(EventType.HUNGRY, EventType.EATING, EventType.DONE);
        assertThat(events).extracting(PhilosopherEvent::lamport).containsExactly(1L, 2L, 3L);
        assertThat(events).extracting(PhilosopherEvent::philosopherId).containsOnly(7);
    }

    @Test
    void l_horlogeContinueDeCroitreAuFilDesCycles() throws Exception {
        EventSink sink = mock(EventSink.class);
        Philosopher p = new Philosopher(1, sink, new Random(1), ms -> { }, 10, 10);
        p.runOneCycle();
        p.runOneCycle();
        assertThat(p.clock()).isEqualTo(6);
    }

    @Test
    void l_etatPasseParHungryEatingPuisRevientAThinking() throws Exception {
        List<Philosopher.State> observed = new ArrayList<>();
        Philosopher[] holder = new Philosopher[1];
        EventSink sink = e -> observed.add(holder[0].state());
        holder[0] = new Philosopher(1, sink, new Random(1), ms -> { }, 10, 10);

        holder[0].runOneCycle();

        assertThat(observed).containsExactly(Philosopher.State.HUNGRY, Philosopher.State.EATING, Philosopher.State.EATING);
        assertThat(holder[0].state()).isEqualTo(Philosopher.State.THINKING);
    }

    @Test
    void lesDureesTireesRestentDansLesBornes() throws Exception {
        List<Long> sleeps = new ArrayList<>();
        Philosopher p = new Philosopher(1, mock(EventSink.class), new Random(), sleeps::add, 50, 20);
        for (int i = 0; i < 200; i++) {
            p.runOneCycle();
        }
        // sleeps alterne : réflexion (<=50), repas (<=20)
        for (int i = 0; i < sleeps.size(); i++) {
            long max = i % 2 == 0 ? 50 : 20;
            assertThat(sleeps.get(i)).isBetween(1L, max);
        }
    }

    @Test
    void unMonitorInjoignableNeCasseJamaisLePhilosophe() throws Exception {
        EventSink sink = mock(EventSink.class);
        doThrow(new RuntimeException("monitor down")).when(sink).send(any());
        Philosopher p = new Philosopher(1, sink, new Random(1), ms -> { }, 10, 10);

        assertThatCode(p::runOneCycle).doesNotThrowAnyException();
        assertThat(p.clock()).isEqualTo(3); // l'horloge avance même si l'envoi échoue
    }

    @Test
    void uneInterruptionArreteLaBoucle() {
        Philosopher p = new Philosopher(1, mock(EventSink.class), new Random(1), ms -> { throw new InterruptedException(); }, 10, 10);
        org.junit.jupiter.api.Assertions.assertThrows(InterruptedException.class, p::runForever);
    }
}
