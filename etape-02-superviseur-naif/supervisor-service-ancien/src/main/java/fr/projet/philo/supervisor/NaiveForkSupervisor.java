package fr.projet.philo.supervisor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * ÉTAPES 2 et 3.1 : implémentation NAÏVE, volontairement défectueuse.
 * <ul>
 *   <li>« vérifier puis écrire » n'est pas atomique : deux threads peuvent obtenir la même fourchette ;</li>
 *   <li>aucune vérification du propriétaire à la libération ;</li>
 *   <li>aucune file d'attente, aucun délai de garde (lease).</li>
 * </ul>
 * Les failles sont reproduites par les tests, PAS corrigées ici (cf. {@link LockedForkSupervisor}).
 */
@Component
@Profile("naive")
public class NaiveForkSupervisor implements ForkSupervisor {

    private final int[] owner;
    /** Pause artificielle entre la vérification et l'écriture : rend la course reproductible en test. */
    private final long raceWindowMs;

    public NaiveForkSupervisor(@Value("${supervisor.forks:5}") int forks,
                               @Value("${supervisor.race-window-ms:0}") long raceWindowMs) {
        this.owner = new int[forks];
        Arrays.fill(owner, FREE);
        this.raceWindowMs = raceWindowMs;
    }

    @Override
    public boolean isAvailable(int fork) {
        return owner[fork] == FREE;
    }

    @Override
    public boolean acquire(int fork, int philosopher) {
        if (owner[fork] == FREE) {      // 1. vérifier
            pause();                    //    (fenêtre où un autre thread peut passer)
            owner[fork] = philosopher;  // 2. écrire  -> course "check-then-act"
            return true;
        }
        return false;
    }

    @Override
    public void release(int fork, int philosopher) {
        owner[fork] = FREE; // n'importe qui peut libérer n'importe quelle fourchette
    }

    @Override
    public boolean acquirePair(int philosopher, int first, int second) {
        if (owner[first] == FREE && owner[second] == FREE) {
            pause();
            owner[first] = philosopher;
            owner[second] = philosopher;
            return true;
        }
        return false;
    }

    @Override
    public void releasePair(int philosopher, int first, int second) {
        owner[first] = FREE;
        owner[second] = FREE;
    }

    @Override
    public List<Integer> owners() {
        List<Integer> copy = new ArrayList<>();
        for (int o : owner) {
            copy.add(o);
        }
        return copy;
    }

    private void pause() {
        if (raceWindowMs > 0) {
            try {
                Thread.sleep(raceWindowMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
