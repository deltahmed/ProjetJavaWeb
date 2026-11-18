package fr.projet.philo.commun;

/** Bornes (ms) des durées aléatoires de réflexion et de repas. */
public record Durations(long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {

    public static Durations defaults() {
        return new Durations(500, 2000, 500, 1500);
    }
}
