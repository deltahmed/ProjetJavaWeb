package fr.projet.philo.etape2.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.commun.Sleeper;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * FAILLE 6 — le superviseur est un POINT UNIQUE DE DÉFAILLANCE : s'il est injoignable, plus aucun philosophe ne mange.
 * Le philosophe ne plante pas, mais il reste affamé tant que le superviseur ne revient pas.
 */
class FailleSuperviseurInjoignableTest {

    @Test
    void sansSuperviseurLePhilosopheResteAffameEtSignaleLesErreurs() throws Exception {
        List<PhilosopherEvent> events = new CopyOnWriteArrayList<>();
        EventEmitter emitter = new EventEmitter("P0", new LamportClock(), events::add, Clock.systemUTC());
        RestClient nowhere = RestClient.create("http://localhost:1");   // port fermé
        NaiveSupervisorForkAccess access = new NaiveSupervisorForkAccess(nowhere, emitter, "P0", 0, 1, 0, 10, Sleeper.REAL);

        Thread t = Thread.ofVirtual().start(() -> {
            try {
                access.acquire();
            } catch (InterruptedException ignored) {
            }
        });
        await().atMost(Duration.ofSeconds(5)).until(() -> events.stream().filter(e -> e.type() == EventType.ERROR).count() >= 3);
        assertThat(t.isAlive()).isTrue();                                                   // toujours en attente
        assertThat(events).noneMatch(e -> e.type() == EventType.FORK_ACQUIRED);             // aucune fourchette obtenue
        t.interrupt();
    }
}
