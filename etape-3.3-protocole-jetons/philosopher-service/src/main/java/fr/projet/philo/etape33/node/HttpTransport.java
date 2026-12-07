package fr.projet.philo.etape33.node;

import fr.projet.philo.etape33.protocol.Message;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Transport HTTP. Les envois partent sur des threads virtuels, jamais sur le thread du moteur.
 * Chaque envoi est protégé par un {@link Retry} Resilience4j : backoff EXPONENTIEL avec GIGUE (les tentatives de pairs
 * différents ne se synchronisent pas) ; délais de connexion et de lecture bornés. Au-delà des tentatives, on abandonne :
 * c'est la retransmission périodique du nœud (même msgId, idempotente) qui reprend la main.
 */
public class HttpTransport implements Transport, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpTransport.class);

    private final int self;
    private final List<String> peers;
    private final RestClient client;
    private final Retry retry;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicLong sent = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();

    public HttpTransport(int self, List<String> peers, int maxAttempts) {
        this.self = self;
        this.peers = peers;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(2000);
        this.client = RestClient.builder().requestFactory(factory).build();
        this.retry = Retry.of("peers", RetryConfig.custom()
                .maxAttempts(Math.max(1, maxAttempts))
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(100, 2.0, 0.5))
                .build());
    }

    @Override
    public void broadcast(Message message) {
        for (int to = 0; to < peers.size(); to++) {
            if (to != self) {
                send(to, message, () -> { });
            }
        }
    }

    @Override
    public void send(int to, Message message, Runnable onAck) {
        executor.submit(() -> {
            try {
                Retry.decorateRunnable(retry, () -> post(to, message)).run();
                sent.incrementAndGet();
                onAck.run();                       // 2xx = accusé de réception
            } catch (RuntimeException e) {
                failed.incrementAndGet();
                log.warn("envoi {} vers P{} abandonné après les tentatives : {}", message.msgId(), to, e.getMessage());
            }
        });
    }

    private void post(int to, Message message) {
        String path = switch (message) {
            case Message.Request r -> "/protocol/request";
            case Message.Token t -> "/protocol/token";
            case Message.Release r -> "/protocol/release";
        };
        client.post().uri(peers.get(to) + path).body(message).retrieve().toBodilessEntity();
    }

    public long sent() {
        return sent.get();
    }

    public long failed() {
        return failed.get();
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
