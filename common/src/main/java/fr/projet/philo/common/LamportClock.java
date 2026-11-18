package fr.projet.philo.common;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Horloge logique de Lamport.
 * <p>
 * Règle appliquée à l'étape 1 : avant chaque événement local, on incrémente l'horloge.
 * La règle de réception (max(local, reçu) + 1) sera ajoutée à l'étape 4, quand les philosophes
 * échangeront des messages entre eux.
 */
public class LamportClock {

    private final AtomicLong value = new AtomicLong(0);

    /** Incrémente l'horloge et renvoie la nouvelle valeur (atomique, utilisable par plusieurs threads). */
    public long tick() {
        return value.incrementAndGet();
    }

    public long current() {
        return value.get();
    }
}
