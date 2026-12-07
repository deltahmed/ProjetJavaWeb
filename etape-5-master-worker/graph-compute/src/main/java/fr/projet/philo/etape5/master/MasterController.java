package fr.projet.philo.etape5.master;

import fr.projet.philo.etape5.graph.GraphSpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** API du master : lancer et suivre des jobs, voir les workers. */
@RestController
@ConditionalOnProperty(name = "graph.role", havingValue = "MASTER")
public class MasterController {

    public record DegreesRequest(GraphSpec graph, Integer partitions) {
    }

    public record ReachRequest(GraphSpec graph, int source, int target, Integer partitions) {
    }

    public record Heartbeat(String workerId, String url) {
    }

    private final JobService jobs;
    private final WorkerRegistry registry;

    public MasterController(JobService jobs, WorkerRegistry registry) {
        this.jobs = jobs;
        this.registry = registry;
    }

    @PostMapping("/api/workers/heartbeat")
    public void heartbeat(@RequestBody Heartbeat h) {
        registry.heartbeat(h.workerId(), h.url());
    }

    @GetMapping("/api/workers")
    public List<WorkerRegistry.Worker> workers() {
        return registry.alive();
    }

    @PostMapping("/api/jobs/degrees")
    public Map<String, String> degrees(@RequestBody DegreesRequest r) {
        int p = r.partitions() != null ? r.partitions() : Math.max(4, 2 * registry.alive().size());
        return Map.of("jobId", jobs.startDegrees(r.graph(), p).id);
    }

    @PostMapping("/api/jobs/reach")
    public Map<String, String> reach(@RequestBody ReachRequest r) {
        int p = r.partitions() != null ? r.partitions() : Math.max(4, 2 * registry.alive().size());
        return Map.of("jobId", jobs.startReach(r.graph(), r.source(), r.target(), p).id);
    }

    @GetMapping("/api/jobs/{id}")
    public ResponseEntity<Map<String, Object>> job(@PathVariable String id) {
        JobService.Job j = jobs.get(id);
        return j == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(view(j));
    }

    @GetMapping("/api/jobs")
    public List<Map<String, Object>> all() {
        return jobs.all().stream().map(MasterController::view).toList();
    }

    static Map<String, Object> view(JobService.Job j) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jobId", j.id);
        m.put("kind", j.kind);
        m.put("status", j.status);
        m.put("tasksTotal", j.tasksTotal.get());
        m.put("tasksDone", j.tasksDone.get());
        m.put("tasksSent", j.tasksSent.get());
        m.put("retries", j.retries.get());
        m.put("speculative", j.speculative.get());
        m.put("lateDuplicates", j.lateDuplicates.get());
        m.put("elapsedMs", (j.finishedMillis == 0 ? System.currentTimeMillis() : j.finishedMillis) - j.startedMillis);
        m.put("result", j.result);
        if (j.error != null) {
            m.put("error", j.error);
        }
        return m;
    }
}
