package fr.projet.philo.etape5.kafka;

import fr.projet.philo.etape5.Task;
import fr.projet.philo.etape5.TaskResult;
import fr.projet.philo.etape5.master.TaskTransport;
import fr.projet.philo.etape5.master.WorkerRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Transport KAFKA du master : publie les tâches sur {@code graph-tasks} et lit les résultats sur {@code graph-results}.
 * Le choix du worker est laissé à Kafka (groupe de consommateurs) : le paramètre {@code worker} est ignoré. Si un worker
 * tombe, Kafka REÉQUILIBRE ses partitions vers les autres ; le timeout du master relance de toute façon la tâche.
 * Chaque master lit les résultats avec son propre groupe (identifiant unique) : les résultats d'un autre master sont ignorés.
 */
public class KafkaTaskTransport implements TaskTransport, AutoCloseable {

    public static final String TASKS = "graph-tasks";
    public static final String RESULTS = "graph-results";
    private static final Logger log = LoggerFactory.getLogger(KafkaTaskTransport.class);

    private final KafkaProducer<String, String> producer;
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final Map<String, CompletableFuture<TaskResult>> pending = new ConcurrentHashMap<>();
    private final Thread consumerThread;
    private volatile boolean running = true;

    public KafkaTaskTransport(String bootstrap) {
        this.producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName(),
                ProducerConfig.MAX_REQUEST_SIZE_CONFIG, 20_000_000,
                ProducerConfig.ACKS_CONFIG, "all"));
        this.consumerThread = Thread.ofPlatform().name("kafka-results").daemon().start(() -> loop(bootstrap));
    }

    @Override
    public CompletableFuture<TaskResult> submit(Task task, WorkerRegistry.Worker worker) {
        CompletableFuture<TaskResult> future = new CompletableFuture<>();
        pending.put(key(task.taskId(), task.attempt()), future);
        future.whenComplete((r, e) -> pending.remove(key(task.taskId(), task.attempt())));
        // clé = taskId : toutes les tentatives d'une même tâche vont dans la même partition (ordre par partition seulement)
        producer.send(new ProducerRecord<>(TASKS, task.jobId() + "/" + task.taskId(), mapper.writeValueAsString(task)),
                (meta, error) -> {
                    if (error != null) {
                        future.completeExceptionally(error);
                    }
                });
        return future;
    }

    private static String key(String taskId, int attempt) {
        return taskId + "#" + attempt;
    }

    private void loop(String bootstrap) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
                ConsumerConfig.GROUP_ID_CONFIG, "master-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest",
                ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, 20_000_000,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName()))) {
            consumer.subscribe(List.of(RESULTS));
            while (running) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(300))) {
                    try {
                        TaskResult result = mapper.readValue(record.value(), TaskResult.class);
                        CompletableFuture<TaskResult> f = pending.get(key(result.taskId(), result.attempt()));
                        if (f != null) {
                            f.complete(result);          // sinon : résultat d'une tentative abandonnée ou d'un autre master
                        }
                    } catch (RuntimeException e) {
                        log.warn("résultat illisible ignoré : {}", e.getMessage());
                    }
                }
            }
        } catch (RuntimeException e) {
            log.error("consommateur de résultats arrêté : {}", e.toString());
        }
    }

    @Override
    public void close() {
        running = false;
        producer.close(Duration.ofSeconds(2));
    }
}
