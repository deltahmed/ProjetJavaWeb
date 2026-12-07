package fr.projet.philo.etape6;

import fr.projet.philo.commun.EventPublisher;
import fr.projet.philo.commun.PhilosopherEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Décorateur : transforme les événements métier en MÉTRIQUES Prometheus avant de les passer au vrai publisher.
 * <ul>
 *   <li>{@code diner_meals_total{philosopher}} : repas (événements DONE) ;</li>
 *   <li>{@code diner_wait_seconds} (histogramme) : attente HUNGRY → EATING ;</li>
 *   <li>{@code diner_messages_sent_total} / {@code diner_messages_received_total} : messages du protocole ;</li>
 *   <li>{@code diner_tokens_ceded_total} : jetons cédés ; {@code diner_retransmissions_total} : retransmissions ;</li>
 *   <li>{@code diner_safety_violations_total} : violations détectées par le moniteur (jamais incrémenté ici : nul par construction).</li>
 * </ul>
 */
public class MetricsEventPublisher implements EventPublisher {

    private final EventPublisher delegate;
    private final MeterRegistry registry;
    private final String philosopher;
    private final Counter meals;
    private final Counter sent;
    private final Counter received;
    private final Counter ceded;
    private final Timer wait;
    private final AtomicLong hungrySince = new AtomicLong();

    public MetricsEventPublisher(EventPublisher delegate, MeterRegistry registry, String philosopher) {
        this.delegate = delegate;
        this.registry = registry;
        this.philosopher = philosopher;
        this.meals = Counter.builder("diner.meals").tag("philosopher", philosopher).register(registry);
        this.sent = Counter.builder("diner.messages.sent").tag("philosopher", philosopher).register(registry);
        this.received = Counter.builder("diner.messages.received").tag("philosopher", philosopher).register(registry);
        this.ceded = Counter.builder("diner.tokens.ceded").tag("philosopher", philosopher).register(registry);
        this.wait = Timer.builder("diner.wait").tag("philosopher", philosopher).publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofMillis(10)).maximumExpectedValue(Duration.ofSeconds(30)).register(registry);
        Counter.builder("diner.retransmissions").tag("philosopher", philosopher).register(registry);
        Counter.builder("diner.safety.violations").tag("philosopher", philosopher).register(registry);
    }

    @Override
    public void publish(PhilosopherEvent e) {
        switch (e.type()) {
            case HUNGRY -> hungrySince.set(System.nanoTime());
            case EATING -> wait.record(Duration.ofNanos(System.nanoTime() - hungrySince.get()));
            case DONE -> meals.increment();
            case REQUEST_BROADCAST -> sent.increment(Double.parseDouble(e.details().getOrDefault("messages", "1")));
            case TOKEN_SENT -> {
                sent.increment();
                ceded.increment();
            }
            case TOKEN_RECEIVED -> received.increment();
            default -> { }
        }
        delegate.publish(e);
    }

    /** Appelé par le nœud à chaque retransmission (minuterie). */
    public void retransmission() {
        registry.counter("diner.retransmissions", "philosopher", philosopher).increment();
    }

}
