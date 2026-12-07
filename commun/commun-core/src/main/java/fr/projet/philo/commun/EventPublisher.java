package fr.projet.philo.commun;

/** Destination des événements. HTTP aux étapes 1 à 5, Kafka à l'étape 6. Ne doit jamais bloquer l'appelant. */
public interface EventPublisher {
    void publish(PhilosopherEvent event);
}
