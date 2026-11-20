package fr.projet.philo.etape2.philosopher;

import fr.projet.philo.commun.Philosopher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** API de démonstration : état courant, pause et reprise (pour montrer le comportement à l'oral). */
@RestController
public class PhilosopherController {

    private final Philosopher philosopher;

    public PhilosopherController(Philosopher philosopher) {
        this.philosopher = philosopher;
    }

    public record StateView(String id, String state, boolean paused, long meals, long waitingMs, long lamport) {
    }

    @GetMapping("/api/state")
    public StateView state() {
        return new StateView(philosopher.id(), philosopher.state().name(), philosopher.paused(), philosopher.meals(),
                philosopher.currentWaitMillis(), philosopher.emitter().lamport().current());
    }

    @PostMapping("/api/pause")
    public StateView pause() {
        philosopher.pause();
        return state();
    }

    @PostMapping("/api/resume")
    public StateView resume() {
        philosopher.resume();
        return state();
    }
}
