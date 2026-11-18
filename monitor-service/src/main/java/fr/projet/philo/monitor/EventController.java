package fr.projet.philo.monitor;

import fr.projet.philo.common.PhilosopherEvent;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EventController {

    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    private final EventStore store;

    public EventController(EventStore store) {
        this.store = store;
    }

    /** 201 si nouvel événement, 200 si doublon (envoi retenté) : dans les deux cas l'émetteur peut arrêter. */
    @PostMapping("/events")
    public ResponseEntity<Void> receive(@RequestBody PhilosopherEvent event) {
        boolean added = store.add(event);
        log.info("événement {} P{} lamport={}{}", event.type(), event.philosopherId(), event.lamport(),
                added ? "" : " (doublon ignoré)");
        return added ? ResponseEntity.status(201).build() : ResponseEntity.ok().build();
    }

    @GetMapping("/history")
    public List<PhilosopherEvent> history() {
        return store.history();
    }

    @GetMapping("/api/state")
    public Map<Integer, EventStore.PhilosopherState> state() {
        return store.states();
    }
}
