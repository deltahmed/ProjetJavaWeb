package fr.projet.philo.philosopher;

/**
 * Stratégie d'accès aux deux fourchettes d'un philosophe. C'est le point d'extension qui distingue
 * les versions du projet : aucune fourchette (étape 1), superviseur (2-3), jetons (4), ZooKeeper (5).
 */
public interface ForkAccess {

    /** Bloque jusqu'à ce que le philosophe détienne ses DEUX fourchettes. */
    void acquire() throws InterruptedException;

    /** Rend les deux fourchettes. */
    void release();
}
