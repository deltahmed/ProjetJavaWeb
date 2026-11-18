package fr.projet.philo.common;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Horloge logique de Lamport.
 * <p>
 * Règle locale : avant chaque événement local, on incrémente l'horloge ({@link #tick()}).
 * Règle de réception (étape 4) : à la réception d'un message horodaté, local = max(local, reçu) + 1
 * ({@link #update(long)}). C'est ce qui rend les horloges de philosophes différents comparables.
 */
public class LamportClock {

    private final AtomicLong value = new AtomicLong(0);

    /** Incrémente l'horloge et renvoie la nouvelle valeur (atomique, utilisable par plusieurs threads). */
    public long tick() {
        return value.incrementAndGet();
    }

    /** Réception d'un message portant l'horloge {@code received} : local = max(local, received) + 1. */
    public long update(long received) {
        return value.updateAndGet(local -> Math.max(local, received) + 1);
    }

    public long current() {
        return value.get();
    }
}
