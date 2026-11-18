package fr.projet.philo.commun;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Publication HTTP ASYNCHRONE et NON BLOQUANTE : {@link #publish} dépose l'événement dans une file bornée et rend la main ;
 * un thread d'arrière-plan l'envoie au moniteur. Si la file est pleine (moniteur lent ou en panne), l'événement est
 * ABANDONNÉ et compté ({@link #dropped()}).
 * <p>
 * Compromis assumé : un outil d'observation ne doit jamais ralentir ou bloquer un philosophe ; en échange, la trace peut
 * avoir des trous (visibles aux numéros de Lamport manquants).
 */
public class HttpEventPublisher implements EventPublisher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(HttpEventPublisher.class);

    private final BlockingQueue<PhilosopherEvent> queue;
    private final RestClient client;
    private final AtomicLong sent = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();
    private final Thread worker;
    private volatile boolean running = true;

    public HttpEventPublisher(String monitorUrl, int capacity) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(1000);
        this.client = RestClient.builder().baseUrl(monitorUrl).requestFactory(factory).build();
        this.queue = new ArrayBlockingQueue<>(capacity);
        this.worker = Thread.ofVirtual().name("event-publisher").start(this::drain);
    }

    @Override
    public void publish(PhilosopherEvent event) {
        if (!queue.offer(event)) {
            dropped.incrementAndGet();
        }
    }

    private void drain() {
        while (running) {
            try {
                PhilosopherEvent event = queue.take();
                send(event);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void send(PhilosopherEvent event) throws InterruptedException {
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                client.post().uri("/api/events").body(event).retrieve().toBodilessEntity();
                sent.incrementAndGet();
                return;
            } catch (RuntimeException e) {
                if (attempt == 3) {
                    dropped.incrementAndGet();
                    log.warn("événement abandonné après 3 tentatives ({}) : {}", e.getMessage(), event.type());
                } else {
                    Thread.sleep(200L * attempt); // moniteur indisponible : on patiente un peu
                }
            }
        }
    }

    public long sent() {
        return sent.get();
    }

    public long dropped() {
        return dropped.get();
    }

    @Override
    public void close() {
        running = false;
        worker.interrupt();
    }
}
