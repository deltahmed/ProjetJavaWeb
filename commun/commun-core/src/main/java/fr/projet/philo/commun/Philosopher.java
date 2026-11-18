package fr.projet.philo.commun;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Boucle d'un philosophe : PENSE → A FAIM → MANGE → PENSE.
 * <p>
 * Tout ce qui est non déterministe est INJECTÉ (aléatoire, attente, horloge via {@link EventEmitter}) : les tests
 * déroulent un cycle complet instantanément et de façon reproductible.
 * <p>
 * Ordre des événements autour du repas (important pour la vérification d'invariants) :
 * {@code acquire → EATING → (repas) → DONE → release}. EATING est émis APRÈS avoir les fourchettes et DONE AVANT de les
 * rendre : l'intervalle [EATING, DONE] est donc inclus dans l'intervalle réel de possession, et si deux intervalles se
 * chevauchent sur une fourchette, c'est une vraie violation (pas de faux positif).
 */
public class Philosopher {

    public enum State { THINKING, HUNGRY, EATING }

    private final String id;
    private final EventEmitter emitter;
    private final ForkAccess forks;
    private final RandomGenerator random;
    private final Sleeper sleeper;
    private final Durations durations;

    private volatile State state = State.THINKING;
    private volatile boolean paused;
    private volatile long hungrySinceMillis;
    private final AtomicLong meals = new AtomicLong();

    public Philosopher(String id, EventEmitter emitter, ForkAccess forks, RandomGenerator random, Sleeper sleeper,
                       Durations durations) {
        this.id = id;
        this.emitter = emitter;
        this.forks = forks;
        this.random = random;
        this.sleeper = sleeper;
        this.durations = durations;
    }

    /** Un cycle complet. InterruptedException = arrêt demandé. */
    public void runOneCycle() throws InterruptedException {
        waitWhilePaused();
        state = State.THINKING;
        sleeper.sleep(between(durations.minThinkMs(), durations.maxThinkMs()));

        waitWhilePaused();
        state = State.HUNGRY;
        hungrySinceMillis = System.currentTimeMillis();
        emitter.emit(EventType.HUNGRY);

        forks.acquire(); // bloque jusqu'aux deux fourchettes (immédiat pour les philosophes « gâtés »)
        List<Integer> held = forks.forks();
        try {
            state = State.EATING;
            emitter.emit(EventType.EATING, held, Map.of());
            sleeper.sleep(between(durations.minEatMs(), durations.maxEatMs()));
            emitter.emit(EventType.DONE, held, Map.of()); // DONE avant de rendre les fourchettes
        } finally {
            forks.release();
        }
        meals.incrementAndGet();
        state = State.THINKING;
    }

    public void runForever() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            runOneCycle();
        }
    }

    private long between(long min, long max) {
        return max <= min ? min : min + random.nextLong(max - min + 1);
    }

    private void waitWhilePaused() throws InterruptedException {
        while (paused) {
            sleeper.sleep(50);
        }
    }

    public void pause() {
        paused = true;
    }

    public void resume() {
        paused = false;
    }

    public String id() {
        return id;
    }

    public State state() {
        return state;
    }

    public boolean paused() {
        return paused;
    }

    public long meals() {
        return meals.get();
    }

    /** Durée d'attente courante en ms (0 si le philosophe n'a pas faim). */
    public long currentWaitMillis() {
        return state == State.HUNGRY ? System.currentTimeMillis() - hungrySinceMillis : 0;
    }

    public EventEmitter emitter() {
        return emitter;
    }
}
