package fr.projet.philo.commun;

/** Attente injectable : les tests unitaires n'utilisent jamais de vrai Thread.sleep. */
@FunctionalInterface
public interface Sleeper {
    void sleep(long millis) throws InterruptedException;

    Sleeper REAL = Thread::sleep;
}
