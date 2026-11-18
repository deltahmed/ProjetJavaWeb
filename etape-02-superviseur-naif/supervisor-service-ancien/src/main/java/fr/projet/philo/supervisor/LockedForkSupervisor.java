package fr.projet.philo.supervisor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * ÉTAPE 3.2 : même contrat, mais « vérifier puis écrire » est une SECTION CRITIQUE protégée par un verrou.
 * Pour la paire, les deux fourchettes sont testées et réservées sous le même verrou : tout ou rien,
 * donc pas de « une fourchette en main en attendant l'autre » (pas de hold-and-wait côté superviseur).
 * <p>
 * Limite : ce verrou est local à UN processus JVM. Avec deux instances du superviseur, il ne protège plus rien
 * (c'est la motivation du protocole distribué, étape 4, et de ZooKeeper, étape 5).
 */
@Component
@Profile("locked")
public class LockedForkSupervisor implements ForkSupervisor {

    private final int[] owner;
    private final ReentrantLock lock = new ReentrantLock();
    private final long raceWindowMs;

    public LockedForkSupervisor(@Value("${supervisor.forks:5}") int forks,
                                @Value("${supervisor.race-window-ms:0}") long raceWindowMs) {
        this.owner = new int[forks];
        Arrays.fill(owner, FREE);
        this.raceWindowMs = raceWindowMs;
    }

    @Override
    public boolean isAvailable(int fork) {
        lock.lock();
        try {
            return owner[fork] == FREE;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean acquire(int fork, int philosopher) {
        lock.lock();
        try {
            if (owner[fork] != FREE) {
                return false;
            }
            pause();
            owner[fork] = philosopher;
            return true;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void release(int fork, int philosopher) {
        lock.lock();
        try {
            if (owner[fork] == philosopher) { // seul le propriétaire peut libérer
                owner[fork] = FREE;
            }
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean acquirePair(int philosopher, int first, int second) {
        lock.lock();
        try {
            if (owner[first] != FREE || owner[second] != FREE) {
                return false;
            }
            pause();
            owner[first] = philosopher;
            owner[second] = philosopher;
            return true;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void releasePair(int philosopher, int first, int second) {
        release(first, philosopher);
        release(second, philosopher);
    }

    @Override
    public List<Integer> owners() {
        lock.lock();
        try {
            List<Integer> copy = new ArrayList<>();
            for (int o : owner) {
                copy.add(o);
            }
            return copy;
        } finally {
            lock.unlock();
        }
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
