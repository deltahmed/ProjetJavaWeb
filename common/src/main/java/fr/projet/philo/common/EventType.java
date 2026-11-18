package fr.projet.philo.common;

/** Les trois événements émis par un philosophe. "Penser" est l'état implicite entre DONE et HUNGRY. */
public enum EventType {
    HUNGRY,
    EATING,
    DONE
}
