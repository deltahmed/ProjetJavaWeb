package fr.projet.philo.commun;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publication Kafka (étape 8) sur le topic {@code philosopher-events}. Comme {@link HttpEventPublisher} elle ne bloque
 * jamais un philosophe : {@code send} est asynchrone, {@code max.block.ms} est court, et un échec est seulement compté.
 * <p>
 * CLÉ du message = identifiant du philosophe : Kafka ne garantit l'ordre que DANS une partition, et tous les messages de même
 * clé vont dans la même partition ⇒ les événements d'un philosophe restent ordonnés (pas ceux de philosophes différents :
 * c'est le rôle des horloges de Lamport côté moniteur).
 */
public class KafkaEventPublisher implements EventPublisher, AutoCloseable {

    public static final String TOPIC = "philosopher-events";
    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaProducer<String, String> producer;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final AtomicLong sent = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();

    public KafkaEventPublisher(String bootstrapServers) {
        this.producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.MAX_BLOCK_MS_CONFIG, 200,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 5000,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 2000,
                ProducerConfig.LINGER_MS_CONFIG, 5));
    }

    @Override
    public void publish(PhilosopherEvent event) {
        try {
            producer.send(new ProducerRecord<>(TOPIC, event.philosopherId(), mapper.writeValueAsString(event)), (meta, error) -> {
                if (error != null) {
                    failed.incrementAndGet();
                    log.debug("événement non publié : {}", error.toString());
                } else {
                    sent.incrementAndGet();
                }
            });
        } catch (RuntimeException e) {
            failed.incrementAndGet();      // jamais d'exception vers le philosophe
        }
    }

    public long sent() {
        return sent.get();
    }

    public long failed() {
        return failed.get();
    }

    @Override
    public void close() {
        producer.close(java.time.Duration.ofSeconds(2));
    }
}
