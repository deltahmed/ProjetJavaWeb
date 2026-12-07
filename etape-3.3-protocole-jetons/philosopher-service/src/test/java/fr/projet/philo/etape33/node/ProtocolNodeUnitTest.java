package fr.projet.philo.etape33.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.etape33.protocol.AttributionStrategy;
import fr.projet.philo.etape33.protocol.Message;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Le nœud avec un transport simulé (Mockito) : ce qu'il envoie, ce qu'il publie, comment il réagit aux messages. */
class ProtocolNodeUnitTest {

    private final Transport transport = mock(Transport.class);
    private final List<PhilosopherEvent> events = new CopyOnWriteArrayList<>();
    private final EventEmitter emitter = new EventEmitter("P1", new LamportClock(), events::add, Clock.systemUTC());

    private ProtocolNode node() {
        return new ProtocolNode(1, 5, transport, emitter, new AttributionStrategy.RingStrategy(), new Random(1), 60_000);
    }

    @Test
    void quandJAiFaimJeDiffuseUneDemandeHorodateeEtEmetsLesEvenements() throws Exception {
        try (ProtocolNode node = node()) {
            Thread t = Thread.ofVirtual().start(() -> {
                try {
                    node.acquire();                              // paire {1,2} : je détiens F1, il me faut F2
                } catch (InterruptedException ignored) {
                }
            });
            ArgumentCaptor<Message> sent = ArgumentCaptor.forClass(Message.class);
            // Deux diffusions : F1 (que je détiens et verrouille) puis F2 (celle qui me manque) ; on examine la première
            verify(transport, timeout(2000).atLeastOnce()).broadcast(sent.capture());
            Message.Request request = (Message.Request) sent.getAllValues().get(0);
            assertThat(request.from()).isEqualTo(1);
            assertThat(request.needed()).isEqualTo(1);
            assertThat(request.forks()).containsExactly(1, 2);
            assertThat(request.vector()).containsKey("P1");      // horloge vectorielle jointe
            await().atMost(Duration.ofSeconds(2)).untilAsserted(() -> assertThat(events).extracting(PhilosopherEvent::type)
                    .contains(EventType.FORK_REQUESTED, EventType.REQUEST_BROADCAST, EventType.FORK_ACQUIRED));
            t.interrupt();
        }
    }

    @Test
    void jeCedeMonJetonAuDemandeurEtJeLeSignale() {
        try (ProtocolNode node = node()) {
            node.receive(new Message.Request("R4-1-1", 4, 9, 1, List.of(1, 4), 1, 9, Map.of("P4", 3L)));
            ArgumentCaptor<Message> sent = ArgumentCaptor.forClass(Message.class);
            verify(transport, timeout(2000)).send(eq(4), sent.capture(), any());
            Message.Token token = (Message.Token) sent.getValue();
            assertThat(token.fork()).isEqualTo(1);
            assertThat(token.version()).isEqualTo(1);
            assertThat(token.vector()).containsKeys("P1", "P4");   // le vecteur a fusionné celui de l'émetteur P4
            await().atMost(Duration.ofSeconds(2)).untilAsserted(() ->
                    assertThat(events).anyMatch(e -> e.type() == EventType.TOKEN_SENT && "P4".equals(e.details().get("to"))));
            assertThat(node.state().held()).isEmpty();
        }
    }

    @Test
    void unMessageInvalideNeTuePasLActeur() {
        try (ProtocolNode node = node()) {
            node.receive(new Message.Request("R9", 9, 1, 1, List.of(0, 1), 99, 1, Map.of()));   // fourchette hors bornes
            node.receive(new Message.Request("R4-1-1", 4, 9, 1, List.of(1, 4), 1, 9, Map.of()));
            verify(transport, timeout(2000)).send(eq(4), any(), any());   // le message suivant est bien traité
        }
    }
}
