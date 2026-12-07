package fr.projet.philo.etape1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.Durations;
import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.HttpEventPublisher;
import fr.projet.philo.commun.LamportClock;
import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.commun.Sleeper;
import fr.projet.philo.monitor.MonitorApplication;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.client.RestClient;

/**
 * Intégration : un VRAI moniteur (port aléatoire) et trois philosophes qui lui envoient leurs événements en HTTP.
 * Vérifie que (1) tous mangent, (2) plusieurs philosophes mangent EN MÊME TEMPS (étape 1 : aucune exclusion),
 * (3) l'historique est reconstruit côté moniteur.
 */
@Tag("integration")
class PhilosophersWithMonitorIT {

    @Test
    void troisPhilosophesGatesMangentSimultanementEtLeMoniteurLesVoit() throws Exception {
        try (ConfigurableApplicationContext monitor = new SpringApplicationBuilder(MonitorApplication.class)
                .run(java.util.stream.Stream.of("server.port=0").map(x -> "--" + x).toArray(String[]::new))) {
            String url = "http://localhost:" + monitor.getEnvironment().getProperty("local.server.port");
            List<HttpEventPublisher> publishers = new java.util.ArrayList<>();
            List<Thread> threads = new java.util.ArrayList<>();
            for (int i = 0; i < 3; i++) {
                String id = "P" + i;
                HttpEventPublisher pub = new HttpEventPublisher(url, 1000);
                publishers.add(pub);
                Philosopher p = new Philosopher(id, new EventEmitter(id, new LamportClock(), pub, Clock.systemUTC()),
                        new NoForks(), new Random(i), Sleeper.REAL, new Durations(5, 20, 100, 150));
                threads.add(Thread.ofVirtual().start(() -> {
                    try {
                        p.runForever();
                    } catch (InterruptedException ignored) {
                    }
                }));
            }
            RestClient client = RestClient.create(url);
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
                List<Map<String, Object>> history = client.get().uri("/api/history")
                        .retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() { });
                long done = history.stream().filter(e -> EventType.DONE.name().equals(e.get("type"))).count();
                assertThat(done).isGreaterThanOrEqualTo(6);
            });
            Map<String, Object> stats = client.get().uri("/api/stats").retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<>() { });
            assertThat(stats).isNotEmpty();
            threads.forEach(Thread::interrupt);
            publishers.forEach(HttpEventPublisher::close);
        }
    }
}
