package fr.projet.philo.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.sun.net.httpserver.HttpServer;
import fr.projet.philo.common.EventType;
import fr.projet.philo.common.PhilosopherEvent;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Intégration : 3 philosophes concurrents envoient de VRAIS appels HTTP à un faux moniteur
 * (serveur JDK qui enregistre les corps reçus). Vérifie la sérialisation JSON et l'ordre par philosophe.
 */
class PhilosophersIntegrationTest {

    private HttpServer fakeMonitor;
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private final List<Thread> threads = new CopyOnWriteArrayList<>();

    @BeforeEach
    void startFakeMonitor() throws Exception {
        fakeMonitor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        fakeMonitor.createContext("/events", ex -> {
            bodies.add(new String(ex.getRequestBody().readAllBytes()));
            ex.sendResponseHeaders(201, -1);
            ex.close();
        });
        fakeMonitor.start();
    }

    @AfterEach
    void stop() {
        threads.forEach(Thread::interrupt);
        fakeMonitor.stop(0);
    }

    @Test
    void troisPhilosophesProduisentChacunUneSequenceValide() {
        String url = "http://localhost:" + fakeMonitor.getAddress().getPort();
        EventSink sink = new HttpEventSink(RestClient.builder().baseUrl(url).build(), 10);

        for (int id = 1; id <= 3; id++) {
            Philosopher p = new Philosopher(id, sink, new Random(), Thread::sleep, 20, 20);
            Thread t = new Thread(() -> {
                try {
                    p.runForever();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
            threads.add(t);
            t.start();
        }

        await().atMost(Duration.ofSeconds(10)).until(() -> bodies.size() >= 60);

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        List<PhilosopherEvent> events = bodies.stream()
                .map(b -> read(mapper, b)).toList();
        Map<Integer, List<PhilosopherEvent>> byId = events.stream()
                .collect(Collectors.groupingBy(PhilosopherEvent::philosopherId));

        assertThat(byId.keySet()).containsExactlyInAnyOrder(1, 2, 3);
        EventType[] cycle = {EventType.HUNGRY, EventType.EATING, EventType.DONE};
        byId.values().forEach(list -> {
            // l'ordre d'ARRIVÉE peut varier légèrement (threads HTTP) : on trie par lamport, comme le monitor
            List<PhilosopherEvent> sorted = list.stream()
                    .sorted(java.util.Comparator.comparingLong(PhilosopherEvent::lamport)).toList();
            for (int i = 0; i < sorted.size(); i++) {
                assertThat(sorted.get(i).type()).isEqualTo(cycle[i % 3]);
                assertThat(sorted.get(i).lamport()).isEqualTo(i + 1); // horloge locale sans trou
            }
        });
    }

    private static PhilosopherEvent read(ObjectMapper mapper, String body) {
        try {
            return mapper.readValue(body, PhilosopherEvent.class);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
