package fr.projet.philo.monitor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Détection d'interblocage par recherche de cycle dans le GRAPHE D'ATTENTE : une arête P → Q signifie
 * « P attend une fourchette que Q détient ». Un cycle = attente circulaire (condition de Coffman) = interblocage
 * (avec une seule instance par ressource, le cycle est nécessaire ET suffisant).
 * <p>
 * Limites : le graphe est reconstruit à partir d'événements observés avec retard ; un cycle transitoire peut apparaître
 * brièvement. Le moniteur n'alerte donc qu'un cycle toujours présent à deux calculs consécutifs.
 */
public final class DeadlockDetector {

    private DeadlockDetector() {
    }

    /** @param waitsFor philosophe → philosophe dont il attend une fourchette. @return un cycle (ids), ou liste vide. */
    public static List<String> findCycle(Map<String, String> waitsFor) {
        for (String start : waitsFor.keySet()) {
            Set<String> path = new LinkedHashSet<>();
            String current = start;
            while (current != null && path.add(current)) {
                current = waitsFor.get(current);
            }
            if (current != null) { // on est retombé sur un nœud déjà visité : cycle
                List<String> all = new ArrayList<>(path);
                return all.subList(all.indexOf(current), all.size());
            }
        }
        return List.of();
    }
}
