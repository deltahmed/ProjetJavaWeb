package fr.projet.philo.commun;

import java.util.List;

/**
 * Stratégie d'accès aux deux fourchettes d'un philosophe : c'est ce qui change d'une étape à l'autre
 * (aucune fourchette, superviseur naïf, paire atomique, jetons, ZooKeeper).
 */
public interface ForkAccess {

    /** Bloque jusqu'à détenir les deux fourchettes. */
    void acquire() throws InterruptedException;

    /** Les fourchettes actuellement détenues (valide entre {@link #acquire()} et {@link #release()}). */
    List<Integer> forks();

    /** Rend les deux fourchettes. */
    void release();
}
