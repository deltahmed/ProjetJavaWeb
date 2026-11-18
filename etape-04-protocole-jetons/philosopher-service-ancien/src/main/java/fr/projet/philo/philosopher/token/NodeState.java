package fr.projet.philo.philosopher.token;

import java.util.List;
import java.util.Map;

/** Photographie de l'état d'un nœud, pour l'observation et les tests. */
public record NodeState(int id, String state, List<Integer> tokensHeld, List<Integer> tokensInTransit,
                        Map<Integer, Map<Integer, Long>> pending, long requestsSent, long tokensSent, long meals) {
}
