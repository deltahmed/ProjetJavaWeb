package fr.projet.philo.commun;

/**
 * Types d'événements. Imposés par le sujet : HUNGRY, EATING, DONE. Les autres sont des ajouts d'observabilité
 * (voir docs/decisions.md) : ils permettent au moniteur de dessiner qui détient quoi et de détecter l'interblocage.
 */
public enum EventType {
    // --- imposés par le sujet ---
    HUNGRY, EATING, DONE,
    // --- ajouts ---
    THINKING,
    FORK_REQUESTED, FORK_ACQUIRED, FORK_RELEASED,
    TOKEN_SENT, TOKEN_RECEIVED,
    REQUEST_BROADCAST, REQUEST_RECEIVED,
    RETRY, TIMEOUT, ERROR
}
