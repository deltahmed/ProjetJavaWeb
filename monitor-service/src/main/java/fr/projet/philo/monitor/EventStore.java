package fr.projet.philo.monitor;

import fr.projet.philo.common.EventType;
import fr.projet.philo.common.PhilosopherEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Mémoire du moniteur (en RAM : tout est perdu au redémarrage, limite assumée à cette étape).
 * <p>
 * Toutes les méthodes sont synchronisées : le serveur web traite chaque POST sur un thread différent,
 * donc l'état partagé doit être protégé.
 */
@Component
public class EventStore {

    /** Ordre d'affichage : par horloge de Lamport, puis par identifiant pour départager (ordre total arbitraire). */
    static final Comparator<PhilosopherEvent> HISTORY_ORDER =
            Comparator.comparingLong(PhilosopherEvent::lamport).thenComparingInt(PhilosopherEvent::philosopherId);

    private final List<PhilosopherEvent> events = new ArrayList<>();
    /** Clés (id, lamport) déjà vues : un philosophe qui retente un envoi ne crée pas de doublon. */
    private final Set<String> seen = new HashSet<>();
    private final Map<Integer, PhilosopherEvent> lastByPhilosopher = new TreeMap<>();

    /** @return true si l'événement est nouveau, false si c'était un doublon (ignoré). */
    public synchronized boolean add(PhilosopherEvent event) {
        if (!seen.add(event.philosopherId() + ":" + event.lamport())) {
            return false;
        }
        events.add(event);
        lastByPhilosopher.merge(event.philosopherId(), event,
                (old, neu) -> neu.lamport() > old.lamport() ? neu : old);
        return true;
    }

    /** Historique reconstruit, trié par (lamport, id). */
    public synchronized List<PhilosopherEvent> history() {
        List<PhilosopherEvent> copy = new ArrayList<>(events);
        copy.sort(HISTORY_ORDER);
        return copy;
    }

    /** État courant déduit du dernier événement (plus grand lamport) de chaque philosophe. */
    public synchronized Map<Integer, PhilosopherState> states() {
        Map<Integer, PhilosopherState> result = new TreeMap<>();
        lastByPhilosopher.forEach((id, last) -> result.put(id, new PhilosopherState(id, toState(last.type()), last.lamport())));
        return result;
    }

    private static String toState(EventType type) {
        return switch (type) {
            case HUNGRY -> "HUNGRY";
            case EATING -> "EATING";
            case DONE -> "THINKING"; // après DONE, le philosophe repense
        };
    }

    public record PhilosopherState(int id, String state, long lastLamport) {
    }
}
