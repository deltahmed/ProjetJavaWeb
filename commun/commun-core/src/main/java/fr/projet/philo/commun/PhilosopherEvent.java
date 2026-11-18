package fr.projet.philo.commun;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Événement envoyé au moniteur.
 *
 * @param philosopherId identifiant de l'émetteur ("P0", "P1", …)
 * @param lamport       horloge de Lamport de l'émetteur à cet événement
 * @param vectorClock   horloge vectorielle (pour détecter la concurrence lors de l'analyse)
 * @param physicalTime  heure physique d'émission (affichage et analyse ; jamais utilisée pour ordonner)
 * @param forks         fourchettes concernées (vide si sans objet)
 * @param details       informations libres (ex. version du jeton, destinataire, tentative)
 */
public record PhilosopherEvent(String philosopherId, EventType type, long lamport, Map<String, Long> vectorClock,
                               Instant physicalTime, List<Integer> forks, Map<String, String> details) {

    public PhilosopherEvent {
        vectorClock = vectorClock == null ? Map.of() : vectorClock;
        forks = forks == null ? List.of() : forks;
        details = details == null ? Map.of() : details;
    }
}
