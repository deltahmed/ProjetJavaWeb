package fr.projet.philo.common;

import java.time.Instant;

/**
 * Événement envoyé par un philosophe au moniteur.
 *
 * @param philosopherId identifiant du philosophe émetteur
 * @param type          HUNGRY, EATING ou DONE
 * @param lamport       valeur de l'horloge logique LOCALE du philosophe au moment de l'événement
 * @param wallClock     heure physique d'émission (information d'affichage uniquement, pas utilisée pour l'ordre)
 */
public record PhilosopherEvent(int philosopherId, EventType type, long lamport, Instant wallClock) {
}
