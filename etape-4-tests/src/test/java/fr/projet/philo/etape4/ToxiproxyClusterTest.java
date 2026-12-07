package fr.projet.philo.etape6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.commun.PhilosopherEvent;
import fr.projet.philo.etape4.PhilosopherApplication;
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
import org.testcontainers.Testcontainers;
import org.testcontainers.toxiproxy.ToxiproxyContainer;

/**
 * RÉSILIENCE avec TOXIPROXY (conteneur) placé entre les 5 philosophes (étape 4, vrais services HTTP) : latence, bande
 * passante réduite, coupure totale d'un nœud. Pour chaque scénario : la SÛRETÉ est toujours préservée ; la VIVACITÉ
 * se rétablit après la panne (Awaitility). Cas où elle ne se rétablit pas : un nœud définitivement mort avec un jeton
 * (voir docs/analyse-tests.md).
 */
@Tag("resilience")
class ToxiproxyClusterTest {

    private static int freePort() throws Exception {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    /**
     * Arguments de ligne de commande (précédence maximale) : plusieurs application.properties sont sur le classpath de ce
     * module (monitor, étapes) et le premier trouvé masquerait de simples propriétés par défaut.
     */
    private static ConfigurableApplicationContext start(Class<?> app, String... props) {
        return new SpringApplicationBuilder(app).run(java.util.Arrays.stream(props).map(x -> "--" + x).toArray(String[]::new));
    }

    @Test
    void latenceBandePassanteEtCoupureNeCassentJamaisLaSureteEtLaViviciteRevient() throws Exception {
        int[] ports = new int[5];
        for (int i = 0; i < 5; i++) {
            ports[i] = freePort();
        }
        Testcontainers.exposeHostPorts(ports);
        List<ConfigurableApplicationContext> contexts = new ArrayList<>();
        try (ToxiproxyContainer toxiproxy = new ToxiproxyContainer("ghcr.io/shopify/toxiproxy:2.12.0")) {
            toxiproxy.start();
            ToxiproxyClient admin = new ToxiproxyClient(toxiproxy.getHost(), toxiproxy.getControlPort());
            Proxy[] proxies = new Proxy[5];
            StringBuilder peers = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                // 8666 + i : ports d'écoute exposés par le conteneur Toxiproxy
                proxies[i] = admin.createProxy("p" + i, "0.0.0.0:" + (8666 + i), "host.testcontainers.internal:" + ports[i]);
                peers.append(i > 0 ? "," : "").append("http://").append(toxiproxy.getHost()).append(':')
                        .append(toxiproxy.getMappedPort(8666 + i));
            }
            ConfigurableApplicationContext monitor = start(MonitorApplication.class, "server.port=0");
            contexts.add(monitor);
            String monitorUrl = "http://localhost:" + monitor.getEnvironment().getProperty("local.server.port");
            for (int i = 0; i < 5; i++) {
                contexts.add(start(PhilosopherApplication.class,
                        "server.port=" + ports[i], "philo.id=P" + i, "philo.total=5", "philo.peers=" + peers,
                        "philo.monitor-url=" + monitorUrl, "philo.strategy=least-contended", "philo.seed=7", "philo.autostart=true", "philo.retransmit-ms=500", "philo.max-retries=2",
                        "philo.min-think-ms=5", "philo.max-think-ms=40", "philo.min-eat-ms=10", "philo.max-eat-ms=40",
                        "spring.application.name=philo" + i, "spring.jmx.enabled=false"));
            }
            RestClient client = RestClient.create(monitorUrl);
            java.util.function.Supplier<Long> meals = () -> client.get().uri("/api/view").retrieve().body(View.class).stats().meals();

            await().atMost(Duration.ofSeconds(60)).until(() -> meals.get() >= 30);          // fonctionnement nominal

            // 1. Latence 800 ms sur le nœud 2, puis bande passante réduite : ralenti mais correct
            var latency = proxies[2].toxics().latency("lat", ToxicDirection.DOWNSTREAM, 800);
            long m1 = meals.get();
            await().atMost(Duration.ofSeconds(90)).until(() -> meals.get() >= m1 + 5);
            latency.remove();
            var bandwidth = proxies[3].toxics().bandwidth("bw", ToxicDirection.DOWNSTREAM, 2);   // 2 Ko/s
            long m2 = meals.get();
            await().atMost(Duration.ofSeconds(90)).until(() -> meals.get() >= m2 + 5);
            bandwidth.remove();

            // 2. Coupure TOTALE du nœud 4 pendant 5 s, puis rétablissement : la vivacité revient
            proxies[4].disable();
            Thread.sleep(5000);
            proxies[4].enable();
            long m3 = meals.get();
            await().atMost(Duration.ofSeconds(90)).until(() -> meals.get() >= m3 + 20);

            List<PhilosopherEvent> trace = client.get().uri("/api/trace.json").retrieve()
                    .body(new ParameterizedTypeReference<>() { });
            assertThat(InvariantChecker.safetyViolations(trace)).as("sûreté préservée dans tous les scénarios").isEmpty();
        } finally {
            contexts.reversed().forEach(ConfigurableApplicationContext::close);
        }
    }
}
