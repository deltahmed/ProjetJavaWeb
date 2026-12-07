package fr.projet.philo.etape7.worker;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Le worker s'annonce au master toutes les secondes (HEARTBEAT) : c'est ainsi qu'il est vivant, et trouvé. */
@Component
@ConditionalOnProperty(name = "graph.role", havingValue = "WORKER")
public class HeartbeatSender {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatSender.class);

    private final RestClient client;
    private final String workerId;
    private final String selfUrl;
    private final String masterUrl;

    public HeartbeatSender(@Value("${graph.worker-id:w0}") String workerId, @Value("${graph.self-url}") String selfUrl,
                           @Value("${graph.master-url}") String masterUrl) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(500);
        f.setReadTimeout(1000);
        this.client = RestClient.builder().requestFactory(f).build();
        this.workerId = workerId;
        this.selfUrl = selfUrl;
        this.masterUrl = masterUrl;
    }

    @Scheduled(fixedDelayString = "${graph.heartbeat-period-ms:1000}")
    public void beat() {
        try {
            client.post().uri(masterUrl + "/api/workers/heartbeat").body(Map.of("workerId", workerId, "url", selfUrl))
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.debug("heartbeat échoué : {}", e.getMessage());
        }
    }
}
