package fr.projet.philo.supervisor;

import java.util.List;

/**
 * Contrat du superviseur : il ne fait qu'attribuer des fourchettes libres et accepter leur restitution.
 * Il ne décide jamais « qui a le droit de manger » (§2 du sujet).
 */
public interface ForkSupervisor {

    int FREE = -1;

    /** §2 : « une fourchette est-elle disponible ? » */
    boolean isAvailable(int fork);

    /** §2 : demande UNE fourchette. @return true si attribuée. */
    boolean acquire(int fork, int philosopher);

    /** §2 : restitue une fourchette. */
    void release(int fork, int philosopher);

    /** §3 : demande DEUX fourchettes ensemble, tout ou rien. @return true si les deux sont attribuées. */
    boolean acquirePair(int philosopher, int first, int second);

    void releasePair(int philosopher, int first, int second);

    /** Propriétaire de chaque fourchette (FREE = -1), pour l'observation. */
    List<Integer> owners();
}
