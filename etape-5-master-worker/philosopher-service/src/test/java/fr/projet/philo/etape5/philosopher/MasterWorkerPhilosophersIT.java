package fr.projet.philo.etape5.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Trois vrais philosophes : P0 est Master, P1 et P2 sont Workers. Ils mangent ET calculent les degrés d'un graphe. */
@Tag("integration")
class MasterWorkerPhilosophersIT {

    private static int freePort() throws Exception {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    private static Map<String, Object> get(String url) {
        return RestClient.create().get().uri(url).retrieve().body(new ParameterizedTypeReference<>() { });
    }

    @Test
    void unPhilosopheMasterRepartitLeCalculEntreLesPhilosophesWorkers() throws Exception {
        int[] ports = {freePort(), freePort(), freePort()};
        String peers = "http://localhost:" + ports[0] + ",http://localhost:" + ports[1] + ",http://localhost:" + ports[2];
        String master = "http://localhost:" + ports[0];
        List<ConfigurableApplicationContext> contexts = new ArrayList<>();
        try {
            for (int i = 0; i < 3; i++) {
                contexts.add(new SpringApplicationBuilder(MasterWorkerPhilosopherApplication.class).run(
                        "--server.port=" + ports[i], "--philo.id=P" + i, "--philo.total=3", "--philo.peers=" + peers,
                        "--philo.monitor-url=http://localhost:1", "--philo.min-think-ms=5", "--philo.max-think-ms=20",
                        "--philo.min-eat-ms=5", "--philo.max-eat-ms=20", "--graph.role=" + (i == 0 ? "MASTER" : "WORKER"),
                        "--graph.worker-id=P" + i, "--graph.self-url=http://localhost:" + ports[i],
                        "--graph.master-url=" + master, "--spring.jmx.enabled=false"));
            }
            await().atMost(Duration.ofSeconds(30)).until(() -> RestClient.create().get().uri(master + "/api/workers")
                    .retrieve().body(List.class).size() == 2);

            RestClient.create().post().uri(master + "/api/jobs/degrees").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"graph\":{\"generator\":\"er\",\"n\":2000,\"m\":10000,\"seed\":1}}").retrieve().toBodilessEntity();

            await().atMost(Duration.ofSeconds(30)).until(() -> "DONE".equals(get(master + "/api/jobs/job-1").get("status")));
            Map<?, ?> result = (Map<?, ?>) get(master + "/api/jobs/job-1").get("result");
            assertThat(((Number) result.get("sumInDegree")).longValue()).isEqualTo(10_000L);

            // ils restent des philosophes : chacun continue de manger
            for (int port : ports) {
                await().atMost(Duration.ofSeconds(30)).until(() -> ((Number) ((Map<?, ?>) get("http://localhost:" + port
                        + "/api/state").get("stats")).get("meals")).longValue() > 0);
            }
        } finally {
            contexts.reversed().forEach(ConfigurableApplicationContext::close);
        }
    }
}
