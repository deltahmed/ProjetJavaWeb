package fr.projet.philo.commun;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Horloge logique de Lamport (1978).
 * <ul>
 *   <li>événement local : {@code L = L + 1} ({@link #tick()}) ;</li>
 *   <li>envoi : on ticke puis on joint L au message ({@link #onSend()}) ;</li>
 *   <li>réception : {@code L = max(L, reçu) + 1} ({@link #onReceive(long)}).</li>
 * </ul>
 * <b>Propriété garantie</b> : si a → b (a « s'est passé avant » b), alors L(a) &lt; L(b).
 * <b>La réciproque est fausse</b> : L(a) &lt; L(b) n'implique pas a → b, donc Lamport ne peut pas dire
 * si deux événements sont concurrents (voir {@link VectorClock}).
 * Thread-safe : un seul compteur atomique.
 */
public class LamportClock {

    private final AtomicLong value = new AtomicLong(0);

    public long tick() {
        return value.incrementAndGet();
    }

    public long onSend() {
        return tick();
    }

    public long onReceive(long remote) {
        return value.updateAndGet(local -> Math.max(local, remote) + 1);
    }

    public long current() {
        return value.get();
    }

    /**
     * Avance l'horloge jusqu'à au moins {@code target}, SANS ajouter 1 (monotone, jamais de recul). Sert à synchroniser
     * l'horloge d'un moteur de protocole pur (qui garde sa propre valeur) avec celle qui estampille les événements.
     */
    public long advanceTo(long target) {
        return value.updateAndGet(local -> Math.max(local, target));
    }
}
