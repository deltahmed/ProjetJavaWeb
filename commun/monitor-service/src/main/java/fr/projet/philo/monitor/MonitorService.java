package fr.projet.philo.monitor;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Calcule la vue courante. Garde le cycle d'interblocage précédent pour n'alerter que sur un cycle PERSISTANT. */
@Service
public class MonitorService {

    private final EventStore store;
    private final String etape;
    private final String variante;
    private List<String> previousCycle = List.of();

    public MonitorService(EventStore store, @Value("${ETAPE:non précisée}") String etape,
                          @Value("${VARIANTE:}") String variante) {
        this.store = store;
        this.etape = etape;
        this.variante = variante;
    }

    public synchronized View view() {
        List<fr.projet.philo.commun.PhilosopherEvent> events = store.arrivalOrder();
        Map<String, String> waits = ViewBuilder.waitsFor(events);
        List<String> cycle = DeadlockDetector.findCycle(waits);
        // Un cycle n'est annoncé que s'il est identique à celui du calcul précédent (évite les faux positifs transitoires).
        List<String> persistent = !cycle.isEmpty() && new java.util.HashSet<>(cycle).equals(new java.util.HashSet<>(previousCycle))
                ? cycle : List.of();
        previousCycle = cycle;
        return ViewBuilder.build(events, etape, variante, System.currentTimeMillis(), persistent);
    }
}
