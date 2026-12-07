package fr.projet.philo.etape33.web;

import fr.projet.philo.commun.Philosopher;
import fr.projet.philo.etape33.node.HttpTransport;
import fr.projet.philo.etape33.node.ProtocolNode;
import fr.projet.philo.etape33.protocol.NodeState;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Observation (GET /api/state) et injection de pannes pour la démonstration (/admin/*). */
@RestController
public class NodeController {

    private final ProtocolNode node;
    private final Philosopher philosopher;
    private final HttpTransport transport;
    private final FaultInjector faults;

    public NodeController(ProtocolNode node, Philosopher philosopher, HttpTransport transport, FaultInjector faults) {
        this.node = node;
        this.philosopher = philosopher;
        this.transport = transport;
        this.faults = faults;
    }

    @GetMapping("/api/state")
    public Map<String, Object> state() {
        NodeState s = node.state();
        Map<String, Object> view = new TreeMap<>();
        view.put("id", philosopher.id());
        view.put("philosopher", philosopher.state().name());
        view.put("paused", philosopher.paused());
        view.put("phase", s.phase().name());
        view.put("lamport", s.lamport());
        view.put("forks", Map.of("a", s.a(), "b", s.b(), "stage", s.stage()));
        Map<Integer, Long> held = new TreeMap<>();
        s.held().forEach((k, t) -> held.put(k, t.version()));
        view.put("tokensHeld", held);
        Map<Integer, String> transit = new TreeMap<>();
        s.inTransit().forEach((k, t) -> transit.put(k, "→P" + t.to() + " v" + t.version()));
        view.put("tokensInTransit", transit);
        view.put("lockedTokens", new java.util.TreeSet<>(s.locked()));
        view.put("pendingRequests", s.pending());
        view.put("stats", Map.of("meals", s.meals(), "requestsSent", s.requestsSent(), "tokensSent", s.tokensSent(),
                "ignoredMessages", s.ignored(), "httpSent", transport.sent(), "httpFailed", transport.failed()));
        view.put("faults", Map.of("latencyMs", faults.latencyMs(), "dropRate", faults.dropRate()));
        return view;
    }

    @PostMapping("/admin/pause")
    public Map<String, Object> pause() {
        philosopher.pause();       // il ne mange plus, mais continue de relayer les jetons
        return state();
    }

    @PostMapping("/admin/resume")
    public Map<String, Object> resume() {
        philosopher.resume();
        return state();
    }

    @PostMapping("/admin/latency")
    public Map<String, Object> latency(@RequestParam long ms) {
        faults.latency(ms);
        return state();
    }

    @PostMapping("/admin/drop-rate")
    public Map<String, Object> dropRate(@RequestParam double p) {
        faults.dropRate(p);
        return state();
    }
}
