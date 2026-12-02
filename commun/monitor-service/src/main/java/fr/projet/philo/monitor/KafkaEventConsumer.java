package fr.projet.philo.monitor;

import fr.projet.philo.commun.KafkaEventPublisher;
import fr.projet.philo.commun.PhilosopherEvent;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consommateur Kafka du moniteur (profil {@code kafka}) : lit {@code philosopher-events} et alimente le même
 * {@link EventStore} que l'API HTTP. Le moniteur est donc DÉCOUPLÉ des philosophes : il peut redémarrer et rejouer le topic
 * (persistance), ou plusieurs consommateurs peuvent lire le même flux. Le store dédoublonne : la livraison « au moins une
 * fois » ne crée pas de doublon.
 */
@Component
@Profile("kafka")
public class KafkaEventConsumer implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventConsumer.class);

    private final Thread thread;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private volatile boolean running = true;

    public KafkaEventConsumer(EventStore store, @Value("${KAFKA_BOOTSTRAP:localhost:9092}") String bootstrap) {
        this.thread = Thread.ofPlatform().name("kafka-event-consumer").daemon().start(() -> loop(store, bootstrap));
    }

    private void loop(EventStore store, String bootstrap) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                ConsumerConfig.GROUP_ID_CONFIG, "monitor",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName()))) {
            consumer.subscribe(List.of(KafkaEventPublisher.TOPIC));
            while (running) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    try {
                        store.add(mapper.readValue(record.value(), PhilosopherEvent.class));
                    } catch (RuntimeException e) {
                        log.warn("événement illisible ignoré : {}", e.getMessage());
                    }
                }
            }
        } catch (RuntimeException e) {
            log.error("consommateur Kafka arrêté : {}", e.toString());
        }
    }

    @Override
    public void destroy() {
        running = false;
        thread.interrupt();
    }
}
