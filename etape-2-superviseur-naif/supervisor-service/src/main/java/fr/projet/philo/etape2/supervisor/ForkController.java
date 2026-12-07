package fr.projet.philo.etape2.supervisor;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** API du superviseur naïf : interroger, demander, libérer une fourchette. */
@RestController
public class ForkController {

    public record ForkRequest(String philosopherId) {
    }

    private final NaiveForkTable table;

    public ForkController(NaiveForkTable table) {
        this.table = table;
    }

    @GetMapping("/api/forks")
    public Map<Integer, String> all() {
        return table.snapshot();
    }

    /** « La fourchette est-elle disponible ? » */
    @GetMapping("/api/forks/{id}")
    public Map<String, Object> available(@PathVariable int id) {
        return Map.of("fork", id, "available", table.isAvailable(id));
    }

    /** 200 si attribuée, 409 sinon (le philosophe réessaiera). */
    @PostMapping("/api/forks/{id}/acquire")
    public ResponseEntity<Map<String, Object>> acquire(@PathVariable int id, @RequestBody ForkRequest body) {
        boolean granted = table.acquire(id, body.philosopherId());
        return ResponseEntity.status(granted ? 200 : 409).body(Map.of("fork", id, "granted", granted));
    }

    @PostMapping("/api/forks/{id}/release")
    public Map<String, Object> release(@PathVariable int id, @RequestBody ForkRequest body) {
        table.release(id, body.philosopherId());
        return Map.of("fork", id, "released", true);
    }
}
