package fr.projet.philo.etape5;

/**
 * Résultat d'une tâche.
 * DEGREES : {@code vertices/outDegrees} (degré sortant exact des sommets possédés) + {@code targetVertices/targetCounts}
 * (nombre d'arêtes entrantes PARTIELLES vers chaque cible, à sommer côté master).
 * EXPAND : {@code targetVertices} = voisins distincts de la frontière (à filtrer côté master avec les sommets déjà visités).
 */
public record TaskResult(String jobId, String taskId, int attempt, String workerId, int[] vertices, int[] outDegrees,
                         int[] targetVertices, int[] targetCounts, long computeMs) {
}
