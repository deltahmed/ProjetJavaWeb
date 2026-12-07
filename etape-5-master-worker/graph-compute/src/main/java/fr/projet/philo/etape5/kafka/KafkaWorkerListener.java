package fr.projet.philo.etape5.kafka;

import fr.projet.philo.etape5.Task;
import fr.projet.philo.etape5.TaskResult;
import fr.projet.philo.etape5.worker.WorkerComputation;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * WORKER Kafka : tous les workers forment UN groupe de consommateurs ({@code graph-workers}) sur {@code graph-tasks}.
 * Kafka répartit les partitions entre eux et les RÉÉQUILIBRE si un worker tombe.
 * <p>
 * Livraison AU MOINS UNE FOIS : l'offset est validé {@code commitSync} APRÈS traitement et publication du résultat ; si le
 * worker tombe entre les deux, la tâche est rejouée par un autre (doublon) — d'où l'idempotence côté master (premier résultat
 * d'un taskId gagnant).
 */
@Component
@Profile("kafka")
@ConditionalOnProperty(name = "graph.role", havingValue = "WORKER")
public class KafkaWorkerListener implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(KafkaWorkerListener.class);

    private final io.micrometer.core.instrument.MeterRegistry registry;
    private final Thread thread;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private volatile boolean running = true;

    public KafkaWorkerListener(@Value("${graph.worker-id:w0}") String workerId,
                               @Value("${KAFKA_BOOTSTRAP:localhost:9092}") String bootstrap,
                               io.micrometer.core.instrument.MeterRegistry registry) {
        this.registry = registry;
        this.thread = Thread.ofPlatform().name("kafka-worker-" + workerId).daemon().start(() -> loop(workerId, bootstrap));
    }

    private void loop(String workerId, String bootstrap) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                ConsumerConfig.GROUP_ID_CONFIG, "graph-workers",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 1,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 10_000,
                ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, 20_000_000,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName()));
             KafkaProducer<String, String> producer = new KafkaProducer<>(Map.of(
                     ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                     ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                     ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                     ProducerConfig.MAX_REQUEST_SIZE_CONFIG, 20_000_000,
                     ProducerConfig.ACKS_CONFIG, "all"))) {
            consumer.subscribe(List.of(KafkaTaskTransport.TASKS));
            while (running) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    try {
                        Task task = mapper.readValue(record.value(), Task.class);
                        TaskResult result = WorkerComputation.run(task, workerId);
                        producer.send(new ProducerRecord<>(KafkaTaskTransport.RESULTS, record.key(), mapper.writeValueAsString(result)))
                                .get();                    // le résultat est durable AVANT de valider l'offset
                        consumer.commitSync();             // validation après traitement : au moins une fois
                        registry.counter("graph.tasks", "status", "done").increment();
                    } catch (RuntimeException | java.util.concurrent.ExecutionException ex) {
                        // une tâche en erreur ne doit pas arrêter le worker : le master la relancera à l'expiration du délai
                        registry.counter("graph.tasks", "status", "failed").increment();
                        log.error("tâche {} en échec : {}", record.key(), ex.toString());
                    }
                }
            }
        } catch (Exception e) {
            log.error("worker Kafka arrêté : {}", e.toString());
        }
    }

    @Override
    public void destroy() {
        running = false;
        thread.interrupt();
    }
}
