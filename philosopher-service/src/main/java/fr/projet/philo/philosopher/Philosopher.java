package fr.projet.philo.philosopher;

import fr.projet.philo.common.EventType;
import fr.projet.philo.common.LamportClock;
import fr.projet.philo.common.PhilosopherEvent;
import java.time.Instant;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logique d'un philosophe : penser -> HUNGRY -> manger (EATING) -> DONE -> penser.
 * <p>
 * Version "gâtée" : aucune ressource partagée, il mange dès qu'il a faim.
 * La logique est séparée de Spring et du temps réel (Sleeper injectable) pour être testable.
 */
public class Philosopher {

    public enum State { THINKING, HUNGRY, EATING }

    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private static final Logger log = LoggerFactory.getLogger(Philosopher.class);

    private final int id;
    private final LamportClock clock;
    private final EventSink sink;
    private final Random random;
    private final Sleeper sleeper;
    private final ForkAccess forks;
    private final long thinkMaxMs;
    private final long eatMaxMs;
    private volatile State state = State.THINKING;

    public Philosopher(int id, EventSink sink, Random random, Sleeper sleeper, long thinkMaxMs, long eatMaxMs) {
        this(id, sink, random, sleeper, thinkMaxMs, eatMaxMs, new NoForksImpl());
    }

    public Philosopher(int id, EventSink sink, Random random, Sleeper sleeper, long thinkMaxMs, long eatMaxMs,
                       ForkAccess forks) {
        this(id, sink, random, sleeper, thinkMaxMs, eatMaxMs, forks, new LamportClock());
    }

    /** Horloge fournie de l'extérieur : partagée avec le protocole de jetons (étape 4). */
    public Philosopher(int id, EventSink sink, Random random, Sleeper sleeper, long thinkMaxMs, long eatMaxMs,
                       ForkAccess forks, LamportClock clock) {
        this.clock = clock;
        this.forks = forks;
        this.id = id;
        this.sink = sink;
        this.random = random;
        this.sleeper = sleeper;
        this.thinkMaxMs = thinkMaxMs;
        this.eatMaxMs = eatMaxMs;
    }

    /** Un cycle complet. Interrompre le thread lève InterruptedException et arrête proprement la boucle. */
    public void runOneCycle() throws InterruptedException {
        state = State.THINKING;
        sleeper.sleep(randomDuration(thinkMaxMs));

        state = State.HUNGRY;
        emit(EventType.HUNGRY);

        forks.acquire(); // bloque tant qu'on n'a pas les deux fourchettes (immédiat pour les gâtés)
        try {
            state = State.EATING;
            emit(EventType.EATING);
            sleeper.sleep(randomDuration(eatMaxMs));
        } finally {
            forks.release();
        }

        emit(EventType.DONE);
        state = State.THINKING;
    }

    public void runForever() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            runOneCycle();
        }
    }

    private long randomDuration(long max) {
        return 1 + (long) (random.nextDouble() * max);
    }

    /** Un monitor injoignable ne doit pas arrêter le philosophe : on journalise et on continue. */
    private void emit(EventType type) {
        PhilosopherEvent event = new PhilosopherEvent(id, type, clock.tick(), Instant.now());
        try {
            sink.send(event);
        } catch (RuntimeException e) {
            log.error("événement perdu (monitor injoignable) : {}", event);
        }
    }

    private static final class NoForksImpl implements ForkAccess {
        public void acquire() { }
        public void release() { }
    }

    public int id() {
        return id;
    }

    public State state() {
        return state;
    }

    public long clock() {
        return clock.current();
    }
}
