package fr.projet.philo.etape33;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.monitor.MonitorApplication;
import fr.projet.philo.monitor.View;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * INTÉGRATION : cinq vrais microservices Spring Boot (ports aléatoires) + un moniteur, dans la même JVM, qui
 * communiquent en HTTP. Tous ont faim en même temps dès le démarrage. On vérifie, sur la TRACE reçue par le moniteur :
 * tous mangent, aucune violation de sûreté, aucun interblocage, équité. Puis une latence injectée sur un nœud ne casse rien.
 */
@Tag("integration")
class FiveNodesIT {

    private static int freePort() throws Exception {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    @Test
    void cinqNoeudsToutLeMondeMangeLaSuretéTientEtUneLatenceRalentitSansCasser() throws Exception {
        List<ConfigurableApplicationContext> contexts = new ArrayList<>();
        try {
            ConfigurableApplicationContext monitor = new SpringApplicationBuilder(fr.projet.philo.monitor.MonitorApplication.class)
                    .run(java.util.stream.Stream.of("server.port=0").map(x -> "--" + x).toArray(String[]::new));
            contexts.add(monitor);
            String monitorUrl = "http://localhost:" + monitor.getEnvironment().getProperty("local.server.port");

            int[] ports = new int[5];
            StringBuilder peers = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                ports[i] = freePort();
                peers.append(i > 0 ? "," : "").append("http://localhost:").append(ports[i]);
            }
            for (int i = 0; i < 5; i++) {
                contexts.add(new SpringApplicationBuilder(PhilosopherApplication.class).run(java.util.stream.Stream.of(
                        "server.port=" + ports[i], "philo.id=P" + i, "philo.total=5", "philo.peers=" + peers,
                        "philo.monitor-url=" + monitorUrl, "philo.strategy=least-contended", "philo.retransmit-ms=300",
                        "philo.min-think-ms=1", "philo.max-think-ms=20", "philo.min-eat-ms=10", "philo.max-eat-ms=40",
                        "spring.application.name=philo" + i, "spring.jmx.enabled=false").map(x -> "--" + x).toArray(String[]::new)));
            }

            RestClient client = RestClient.create(monitorUrl);
            await().atMost(Duration.ofSeconds(60)).until(() -> {
                View v = client.get().uri("/api/view").retrieve().body(View.class);
                return v.stats().mealsByPhilosopher().size() == 5
                        && v.stats().mealsByPhilosopher().values().stream().allMatch(m -> m >= 10);
            });

            // Latence de 150 ms sur P2 : le système reste correct, seulement plus lent
            RestClient p2 = RestClient.create("http://localhost:" + ports[2]);
            p2.post().uri("/admin/latency?ms=150").retrieve().toBodilessEntity();
            long before = client.get().uri("/api/view").retrieve().body(View.class).stats().meals();
            await().atMost(Duration.ofSeconds(60)).until(() ->
                    client.get().uri("/api/view").retrieve().body(View.class).stats().meals() >= before + 10);

            List<PhilosopherEvent> trace = client.get().uri("/api/trace.json").retrieve()
                    .body(new ParameterizedTypeReference<>() { });
            assertThat(InvariantChecker.safetyViolations(trace)).as("trace complète : aucune fourchette partagée").isEmpty();
            View view = client.get().uri("/api/view").retrieve().body(View.class);
            assertThat(view.alerts()).isEmpty();
            assertThat(view.stats().jainIndex()).isGreaterThan(0.7);
            assertThat(view.stats().messagesPerMeal()).isGreaterThan(0);
        } finally {
            contexts.reversed().forEach(ConfigurableApplicationContext::close);
        }
    }
}
