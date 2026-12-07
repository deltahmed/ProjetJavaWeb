package fr.projet.philo.monitor;

import fr.projet.philo.commun.PhilosopherEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Mémoire du moniteur : bornée (les plus anciens événements sont oubliés) et thread-safe.
 * <p>
 * Le serveur web traite chaque POST sur un thread différent : toutes les méthodes sont synchronisées.
 * <p>
 * <b>Ordre de l'historique</b> : tri total par (lamport, philosopherId). Ce que cela garantit : l'ordre propre à chaque
 * philosophe, et la causalité quand des messages sont échangés (étapes 3.3+). Ce que cela NE garantit PAS : à l'étape 1, les
 * horloges sont purement locales (aucun message entre philosophes), donc l'ordre entre philosophes est un départage arbitraire.
 */
@Component
public class EventStore {

    private final int capacity;
    private final List<PhilosopherEvent> events = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private final AtomicLong version = new AtomicLong();

    public EventStore(@Value("${monitor.capacity:20000}") int capacity) {
        this.capacity = capacity;
    }

    /** @return true si nouvel événement, false si doublon (un envoi retenté ne crée pas de doublon). */
    public synchronized boolean add(PhilosopherEvent e) {
        if (!seen.add(key(e))) {
            return false;
        }
        events.add(e);
        if (events.size() > capacity) {
            PhilosopherEvent old = events.remove(0);
            seen.remove(key(old));
        }
        version.incrementAndGet();
        return true;
    }

    /**
     * Identité d'un événement. L'heure physique en fait partie : un philosophe redémarré repart avec une horloge de Lamport
     * à zéro, et ses nouveaux événements ne doivent pas passer pour des doublons des anciens.
     */
    private static String key(PhilosopherEvent e) {
        return e.philosopherId() + ":" + e.lamport() + ":" + e.type() + ":" + e.physicalTime();
    }

    /** Historique trié par (lamport, id). */
    public synchronized List<PhilosopherEvent> history() {
        List<PhilosopherEvent> copy = new ArrayList<>(events);
        copy.sort(Comparator.comparingLong(PhilosopherEvent::lamport).thenComparing(PhilosopherEvent::philosopherId));
        return copy;
    }

    /** Événements dans l'ordre d'arrivée (utile pour les vues qui replient l'état). */
    public synchronized List<PhilosopherEvent> arrivalOrder() {
        return new ArrayList<>(events);
    }

    public synchronized void reset() {
        events.clear();
        seen.clear();
        version.incrementAndGet();
    }

    /** Compteur qui change à chaque modification : sert à ne diffuser que quand c'est utile. */
    public long version() {
        return version.get();
    }
}
