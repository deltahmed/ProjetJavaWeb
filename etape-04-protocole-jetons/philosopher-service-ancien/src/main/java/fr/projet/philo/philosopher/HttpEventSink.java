package fr.projet.philo.philosopher;

import fr.projet.philo.common.PhilosopherEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Envoie les événements au monitor par HTTP, avec quelques tentatives.
 * Le monitor ignore les doublons (clé id+lamport), donc renvoyer est sans danger.
 */
@Component
public class HttpEventSink implements EventSink {

    private static final Logger log = LoggerFactory.getLogger(HttpEventSink.class);
    static final int MAX_ATTEMPTS = 3;

    private final RestClient client;
    private final long retryDelayMs;

    @Autowired
    public HttpEventSink(RestClient.Builder builder, PhilosopherProperties props) {
        this(builder.baseUrl(props.monitorUrl()).build(), 200);
    }

    HttpEventSink(RestClient client, long retryDelayMs) {
        this.client = client;
        this.retryDelayMs = retryDelayMs;
    }

    @Override
    public void send(PhilosopherEvent event) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                client.post().uri("/events").body(event).retrieve().toBodilessEntity();
                return;
            } catch (RuntimeException e) {
                last = e;
                log.warn("envoi {} échoué (tentative {}/{}): {}", event, attempt, MAX_ATTEMPTS, e.getMessage());
                pause();
            }
        }
        throw last;
    }

    private void pause() {
        try {
            Thread.sleep(retryDelayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
