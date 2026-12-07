package fr.projet.philo.commun;

import java.time.Clock;
import java.util.List;
import java.util.Map;

/**
 * Fabrique et publie les événements d'UN philosophe : tick des horloges, horodatage physique (Clock injectée),
 * publication. Partagé entre la boucle du philosophe et sa stratégie d'accès aux fourchettes, qui avancent donc
 * la MÊME horloge de Lamport.
 */
public class EventEmitter {

    private final String philosopherId;
    private final LamportClock lamport;
    private final VectorClock vector = new VectorClock();
    private final EventPublisher publisher;
    private final Clock clock;

    public EventEmitter(String philosopherId, LamportClock lamport, EventPublisher publisher, Clock clock) {
        this.philosopherId = philosopherId;
        this.lamport = lamport;
        this.publisher = publisher;
        this.clock = clock;
    }

    public PhilosopherEvent emit(EventType type, List<Integer> forks, Map<String, String> details) {
        PhilosopherEvent event = new PhilosopherEvent(philosopherId, type, lamport.tick(), vector.tick(philosopherId),
                clock.instant(), forks, details);
        publisher.publish(event);
        return event;
    }

    public PhilosopherEvent emit(EventType type) {
        return emit(type, List.of(), Map.of());
    }

    /** Réception d'un message portant les horloges d'un pair (étape 3.3) : met à jour Lamport ET le vecteur. */
    public void onReceive(long remoteLamport, Map<String, Long> remoteVector) {
        lamport.onReceive(remoteLamport);
        vector.onReceive(philosopherId, remoteVector == null ? Map.of() : remoteVector);
    }

    public String philosopherId() {
        return philosopherId;
    }

    public LamportClock lamport() {
        return lamport;
    }

    public VectorClock vector() {
        return vector;
    }
}
