package fr.projet.philo.etape6;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param id           identifiant « P3 » ; vide ⇒ déduit du nom du pod StatefulSet (philosopher-3 → P3)
 * @param events       http (POST /api/events) | kafka (topic philosopher-events)
 * @param peers        URL de tous les philosophes ; sur Kubernetes : DNS stable du Service headless
 */
@ConfigurationProperties(prefix = "philo")
public record PhilosopherProperties(String id, String podName, int total, List<String> peers, String monitorUrl, String events,
                                    String kafkaBootstrap, String strategy, long seed, boolean autostart, long retransmitMs,
                                    int maxRetries, long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {

    public PhilosopherProperties {
        if ((id == null || id.isBlank()) && podName != null && !podName.isBlank()) {
            id = "P" + podName.substring(podName.lastIndexOf('-') + 1);
        }
        if (id == null || id.isBlank()) {
            id = "P0";
        }
    }

    public int index() {
        return Integer.parseInt(id.substring(1));
    }
}
