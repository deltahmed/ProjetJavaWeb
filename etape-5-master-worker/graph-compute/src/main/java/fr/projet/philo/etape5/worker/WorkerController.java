package fr.projet.philo.etape5.worker;

import fr.projet.philo.etape5.Task;
import fr.projet.philo.etape5.TaskResult;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** WORKER : calcule la tâche reçue. Pannes injectables pour les démonstrations (/admin/delay, /admin/fail). */
@RestController
@ConditionalOnProperty(name = "graph.role", havingValue = "WORKER")
public class WorkerController {

    private final String workerId;
    private volatile long delayMs;
    private volatile boolean failing;
    private final AtomicLong done = new AtomicLong();
    private final io.micrometer.core.instrument.MeterRegistry registry;

    public WorkerController(@Value("${graph.worker-id:w0}") String workerId, io.micrometer.core.instrument.MeterRegistry registry) {
        this.workerId = workerId;
        this.registry = registry;
    }

    @PostMapping("/api/tasks")
    public ResponseEntity<TaskResult> run(@RequestBody Task task) throws InterruptedException {
        if (failing) {
            registry.counter("graph.tasks", "status", "failed").increment();
            return ResponseEntity.status(500).build();
        }
        if (delayMs > 0) {
            Thread.sleep(delayMs);                       // worker lent
        }
        TaskResult result = WorkerComputation.run(task, workerId);
        done.incrementAndGet();
        registry.counter("graph.tasks", "status", "done").increment();
        return ResponseEntity.ok(result);
    }

    @PostMapping("/admin/delay")
    public Map<String, Object> delay(@RequestParam long ms) {
        this.delayMs = ms;
        return state();
    }

    @PostMapping("/admin/fail")
    public Map<String, Object> fail(@RequestParam boolean on) {
        this.failing = on;
        return state();
    }

    @GetMapping("/api/worker")
    public Map<String, Object> state() {
        return Map.of("workerId", workerId, "delayMs", delayMs, "failing", failing, "tasksDone", done.get());
    }
}
