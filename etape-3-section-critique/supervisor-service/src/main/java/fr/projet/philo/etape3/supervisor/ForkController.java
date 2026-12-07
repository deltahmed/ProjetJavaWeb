package fr.projet.philo.etape3.supervisor;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** API du superviseur : la paire est demandée et rendue en une seule requête. */
@RestController
public class ForkController {

    public record PairRequest(String philosopherId) {
    }

    private final ForkTable table;

    public ForkController(ForkTable table) {
        this.table = table;
    }

    @GetMapping("/api/forks")
    public Map<Integer, String> all() {
        return table.snapshot();
    }

    /** 200 si la paire est réservée, 409 sinon. */
    @PostMapping("/api/forks/acquire-pair")
    public ResponseEntity<Map<String, Object>> acquirePair(@RequestBody PairRequest body) {
        boolean granted = table.acquirePair(body.philosopherId());
        return ResponseEntity.status(granted ? 200 : 409).body(Map.of("granted", granted));
    }

    @PostMapping("/api/forks/release-pair")
    public Map<String, Object> releasePair(@RequestBody PairRequest body) {
        table.releasePair(body.philosopherId());
        return Map.of("released", true);
    }
}
