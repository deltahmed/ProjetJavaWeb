package fr.projet.philo.commun;

/** Destination des événements. HTTP aux étapes 1 à 7, Kafka à l'étape 8. Ne doit jamais bloquer l'appelant. */
public interface EventPublisher {
    void publish(PhilosopherEvent event);
}
