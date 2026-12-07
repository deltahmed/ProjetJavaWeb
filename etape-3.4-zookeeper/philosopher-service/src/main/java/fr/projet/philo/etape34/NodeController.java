package fr.projet.philo.etape34;

import fr.projet.philo.commun.Philosopher;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NodeController {

    private final Philosopher philosopher;
    private final ZkForkAccess access;

    public NodeController(Philosopher philosopher, ZkForkAccess access) {
        this.philosopher = philosopher;
        this.access = access;
    }

    @GetMapping("/api/state")
    public Map<String, Object> state() {
        Map<String, Object> v = new TreeMap<>();
        v.put("id", philosopher.id());
        v.put("state", philosopher.state().name());
        v.put("meals", philosopher.meals());
        v.put("forks", access.forks());
        v.put("fencingToken", access.lastFencingToken());
        v.put("sessionLost", access.sessionLost());
        v.put("lockTimeouts", access.timeouts());
        v.put("paused", philosopher.paused());
        return v;
    }

    @PostMapping("/admin/pause")
    public Map<String, Object> pause() {
        philosopher.pause();
        return state();
    }

    @PostMapping("/admin/resume")
    public Map<String, Object> resume() {
        philosopher.resume();
        return state();
    }
}
