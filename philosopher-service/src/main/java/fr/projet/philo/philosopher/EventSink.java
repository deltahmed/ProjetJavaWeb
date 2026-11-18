package fr.projet.philo.philosopher;

import fr.projet.philo.common.PhilosopherEvent;

/** Destination des événements. Interface = on peut la remplacer par un mock dans les tests unitaires. */
public interface EventSink {
    void send(PhilosopherEvent event);
}
