package fr.projet.philo.monitor;

import fr.projet.philo.commun.PhilosopherEvent;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class MonitorController {

    private static final Logger log = LoggerFactory.getLogger(MonitorController.class);

    private final EventStore store;
    private final MonitorService service;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private long lastPushedVersion = -1;

    public MonitorController(EventStore store, MonitorService service) {
        this.store = store;
        this.service = service;
    }

    /** 201 : nouvel événement ; 200 : doublon (envoi retenté). */
    @PostMapping("/api/events")
    public ResponseEntity<Void> receive(@RequestBody PhilosopherEvent event) {
        boolean added = store.add(event);
        log.debug("événement {} {} lamport={}", event.philosopherId(), event.type(), event.lamport());
        return added ? ResponseEntity.status(201).build() : ResponseEntity.ok().build();
    }

    @GetMapping("/api/history")
    public List<PhilosopherEvent> history() {
        return store.history();
    }

    @GetMapping("/api/philosophers")
    public List<View.PhilosopherView> philosophers() {
        return service.view().philosophers();
    }

    @GetMapping("/api/forks")
    public Map<String, Object> forks() {
        View v = service.view();
        return Map.of("forks", v.forks(), "tokens", v.tokens());
    }

    @GetMapping("/api/stats")
    public View.Stats stats() {
        return service.view().stats();
    }

    @GetMapping("/api/view")
    public View view() {
        return service.view();
    }

    @GetMapping("/api/trace.json")
    public List<PhilosopherEvent> traceJson() {
        return store.history();
    }

    @GetMapping(value = "/api/trace.csv", produces = "text/csv")
    public String traceCsv() {
        String header = "lamport,philosopher,type,physicalTime,forks,details\n";
        return header + store.history().stream().map(e -> e.lamport() + "," + e.philosopherId() + "," + e.type() + ","
                + e.physicalTime() + ",\"" + e.forks() + "\",\"" + e.details() + "\"").collect(Collectors.joining("\n"));
    }

    @PostMapping("/api/reset")
    public void reset() {
        store.reset();
    }

    /** Flux Server-Sent Events : le tableau de bord reçoit la vue complète à chaque changement. */
    @GetMapping(value = "/api/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("view").data(service.view(), MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    /** Diffusion toutes les 300 ms, seulement s'il y a du nouveau (ou pour rafraîchir les durées d'attente). */
    @Scheduled(fixedDelay = 300)
    void push() {
        if (emitters.isEmpty()) {
            return;
        }
        long version = store.version();
        boolean changed = version != lastPushedVersion;
        lastPushedVersion = version;
        View view = service.view();
        boolean waiting = view.philosophers().stream().anyMatch(p -> p.waitingMillis() > 0);
        if (!changed && !waiting) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("view").data(view, MediaType.APPLICATION_JSON));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter);
            }
        }
    }
}
