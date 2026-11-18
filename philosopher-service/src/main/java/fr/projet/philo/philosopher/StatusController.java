package fr.projet.philo.philosopher;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatusController {

    private final PhilosopherRunner runner;

    public StatusController(PhilosopherRunner runner) {
        this.runner = runner;
    }

    @GetMapping("/status")
    public Status status() {
        Philosopher p = runner.philosopher();
        return new Status(p.id(), p.state().name(), p.clock());
    }

    public record Status(int id, String state, long lamport) {
    }
}
