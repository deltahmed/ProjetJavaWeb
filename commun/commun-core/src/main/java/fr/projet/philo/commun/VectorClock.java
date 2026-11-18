package fr.projet.philo.commun;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeMap;

/**
 * Horloge vectorielle : un compteur par processus. Contrairement à Lamport, elle CARACTÉRISE la causalité :
 * a → b  si et seulement si  V(a) &lt; V(b). Si ni V(a) &lt; V(b) ni V(b) &lt; V(a), les événements sont <b>concurrents</b>.
 * Coût : un message de taille N au lieu d'un entier. Utilisée ici pour l'analyse des traces, pas pour le protocole.
 * Thread-safe (méthodes synchronisées).
 */
public class VectorClock {

    public enum Order { BEFORE, AFTER, EQUAL, CONCURRENT }

    private final Map<String, Long> counters = new HashMap<>();

    /** Événement local du processus {@code self}. */
    public synchronized Map<String, Long> tick(String self) {
        counters.merge(self, 1L, Long::sum);
        return snapshot();
    }

    /** Réception : fusion composante par composante (max), puis tick local. */
    public synchronized Map<String, Long> onReceive(String self, Map<String, Long> remote) {
        remote.forEach((k, v) -> counters.merge(k, v, Math::max));
        return tick(self);
    }

    public synchronized Map<String, Long> snapshot() {
        return new TreeMap<>(counters);
    }

    /** Compare deux vecteurs (une composante absente vaut 0). */
    public static Order compare(Map<String, Long> a, Map<String, Long> b) {
        boolean aLess = false;
        boolean bLess = false;
        var keys = new HashSet<>(a.keySet());
        keys.addAll(b.keySet());
        for (String k : keys) {
            long x = a.getOrDefault(k, 0L);
            long y = b.getOrDefault(k, 0L);
            if (x < y) {
                aLess = true;
            } else if (x > y) {
                bLess = true;
            }
        }
        if (aLess && bLess) {
            return Order.CONCURRENT;
        }
        if (aLess) {
            return Order.BEFORE;
        }
        if (bLess) {
            return Order.AFTER;
        }
        return Order.EQUAL;
    }
}
