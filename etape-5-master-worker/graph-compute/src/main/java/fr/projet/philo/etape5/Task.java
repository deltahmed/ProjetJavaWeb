package fr.projet.philo.etape7;

/**
 * Tâche envoyée à un worker : {@code {jobId, taskId, attempt, partition}} (partition au format CSR : le sommet
 * {@code vertices[i]} a pour voisins {@code targets[offsets[i] .. offsets[i+1])}).
 * {@code taskId} identifie la tâche LOGIQUE ; {@code attempt} compte ses (ré)exécutions : un résultat est idempotent par taskId.
 */
public record Task(String jobId, String taskId, int attempt, Kind kind, int[] vertices, int[] offsets, int[] targets) {

    public enum Kind { DEGREES, EXPAND }

    public Task withAttempt(int newAttempt) {
        return new Task(jobId, taskId, newAttempt, kind, vertices, offsets, targets);
    }
}
