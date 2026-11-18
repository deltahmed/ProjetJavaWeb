package fr.projet.philo.supervisor;

import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ForkController {

    private final ForkSupervisor supervisor;

    public ForkController(ForkSupervisor supervisor) {
        this.supervisor = supervisor;
    }

    /** « La fourchette i est-elle disponible ? » */
    @GetMapping("/forks/{fork}")
    public Map<String, Object> available(@PathVariable int fork) {
        return Map.of("fork", fork, "available", supervisor.isAvailable(fork));
    }

    @GetMapping("/forks")
    public List<Integer> owners() {
        return supervisor.owners();
    }

    @PostMapping("/forks/{fork}/acquire")
    public ResponseEntity<Map<String, Boolean>> acquire(@PathVariable int fork, @RequestParam int philosopher) {
        return reply(supervisor.acquire(fork, philosopher));
    }

    @PostMapping("/forks/{fork}/release")
    public void release(@PathVariable int fork, @RequestParam int philosopher) {
        supervisor.release(fork, philosopher);
    }

    @PostMapping("/forks/acquire-pair")
    public ResponseEntity<Map<String, Boolean>> acquirePair(@RequestParam int philosopher,
                                                            @RequestParam int first, @RequestParam int second) {
        return reply(supervisor.acquirePair(philosopher, first, second));
    }

    @PostMapping("/forks/release-pair")
    public void releasePair(@RequestParam int philosopher, @RequestParam int first, @RequestParam int second) {
        supervisor.releasePair(philosopher, first, second);
    }

    /** 200 si attribuée, 409 (conflit) sinon : le client réessaiera. */
    private static ResponseEntity<Map<String, Boolean>> reply(boolean granted) {
        return ResponseEntity.status(granted ? 200 : 409).body(Map.of("granted", granted));
    }
}
