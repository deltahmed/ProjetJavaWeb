package fr.projet.philo.etape8;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.PhilosopherEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MetricsAndConfigTest {

    private static PhilosopherEvent e(EventType t, Map<String, String> details) {
        return new PhilosopherEvent("P1", t, 1, Map.of(), Instant.now(), List.of(), details);
    }

    @Test
    void lesEvenementsMetierDeviennentDesMetriquesEtSontTransmis() throws Exception {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        List<PhilosopherEvent> forwarded = new ArrayList<>();
        MetricsEventPublisher p = new MetricsEventPublisher(forwarded::add, registry, "P1");
        p.publish(e(EventType.HUNGRY, Map.of()));
        Thread.sleep(15);
        p.publish(e(EventType.EATING, Map.of()));
        p.publish(e(EventType.DONE, Map.of()));
        p.publish(e(EventType.REQUEST_BROADCAST, Map.of("messages", "4")));
        p.publish(e(EventType.TOKEN_SENT, Map.of()));
        p.publish(e(EventType.TOKEN_RECEIVED, Map.of()));
        p.retransmission();
        assertThat(registry.counter("diner.meals", "philosopher", "P1").count()).isEqualTo(1);
        assertThat(registry.counter("diner.messages.sent", "philosopher", "P1").count()).isEqualTo(5);   // 4 + 1 jeton
        assertThat(registry.counter("diner.messages.received", "philosopher", "P1").count()).isEqualTo(1);
        assertThat(registry.counter("diner.tokens.ceded", "philosopher", "P1").count()).isEqualTo(1);
        assertThat(registry.counter("diner.retransmissions", "philosopher", "P1").count()).isEqualTo(1);
        assertThat(registry.timer("diner.wait", "philosopher", "P1").count()).isEqualTo(1);
        assertThat(forwarded).hasSize(6);
    }

    @Test
    void lIdentifiantSeDeduitDuNomDuPodStatefulSet() {
        PhilosopherProperties p = new PhilosopherProperties("", "philosopher-3", 5, List.of(), "m", "http", "k", "ring", 1, false,
                1000, 3, 1, 2, 1, 2);
        assertThat(p.id()).isEqualTo("P3");
        assertThat(p.index()).isEqualTo(3);
        assertThat(new PhilosopherProperties("P2", "", 5, List.of(), "m", "http", "k", "ring", 1, false, 1000, 3, 1, 2, 1, 2).id())
                .isEqualTo("P2");
    }
}
