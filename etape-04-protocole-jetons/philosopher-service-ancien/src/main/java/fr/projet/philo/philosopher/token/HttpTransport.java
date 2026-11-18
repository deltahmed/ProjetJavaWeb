package fr.projet.philo.philosopher.token;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Transport HTTP vers les autres philosophes. Chaque envoi est fait sur un thread virtuel : l'appelant ne bloque jamais
 * (contrat de {@link Transport}). Un échec est seulement journalisé : c'est la retransmission périodique du nœud qui réessaie.
 * Délais : connexion 1 s, lecture 2 s (sinon un pair lent bloquerait un thread indéfiniment).
 */
public class HttpTransport implements Transport, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpTransport.class);

    private final List<String> peers;
    private final RestClient client;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public HttpTransport(List<String> peers) {
        this.peers = peers;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(2000);
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void sendRequest(int to, RequestMsg message) {
        executor.submit(() -> post(to, "/protocol/request", message));
    }

    @Override
    public void sendToken(int to, TokenMsg message, Runnable onAck) {
        executor.submit(() -> {
            if (post(to, "/protocol/token", message)) {
                onAck.run(); // 2xx = accusé de réception
            }
        });
    }

    private boolean post(int to, String path, Object body) {
        try {
            client.post().uri(peers.get(to) + path).body(body).retrieve().toBodilessEntity();
            return true;
        } catch (RuntimeException e) {
            log.warn("envoi vers P{}{} échoué : {}", to, path, e.getMessage());
            return false;
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
