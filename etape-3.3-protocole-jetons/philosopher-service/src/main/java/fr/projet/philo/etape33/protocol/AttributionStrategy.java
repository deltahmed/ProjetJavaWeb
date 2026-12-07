package fr.projet.philo.etape33.protocol;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * RÈGLE D'ATTRIBUTION DES DEUX FOURCHETTES : quelles deux fourchettes un philosophe affamé demande-t-il ?
 * (Le sujet dit « deux fourchettes quelconques » : le protocole accepte n'importe quelle paire.)
 * La paire choisie est incluse dans la demande diffusée.
 */
public interface AttributionStrategy {

    /**
     * @param me     indice du philosophe
     * @param n      nombre de fourchettes
     * @param demand fourchette → nombre de demandes mémorisées (contention observée localement)
     * @return deux fourchettes distinctes
     */
    int[] choose(int me, int n, Map<Integer, Integer> demand, RandomGenerator random);

    /** Anneau classique : la fourchette de gauche (i) et celle de droite (i+1 mod N). Déterministe. */
    final class RingStrategy implements AttributionStrategy {
        @Override
        public int[] choose(int me, int n, Map<Integer, Integer> demand, RandomGenerator random) {
            return new int[] {me, (me + 1) % n};
        }
    }

    /** Deux fourchettes tirées au hasard, indépendamment de la contention. */
    final class RandomPairStrategy implements AttributionStrategy {
        @Override
        public int[] choose(int me, int n, Map<Integer, Integer> demand, RandomGenerator random) {
            int x = random.nextInt(n);
            int y;
            do {
                y = random.nextInt(n);
            } while (y == x);
            return new int[] {x, y};
        }
    }

    /**
     * Les deux fourchettes LES MOINS DEMANDÉES d'après les demandes mémorisées localement (égalités tirées au hasard).
     * Défaut : répartir la charge réduit les attentes (on évite les fourchettes déjà convoitées) ; chaque nœud ne voit
     * que les demandes déjà reçues, donc le choix est heuristique, jamais une garantie : la correction (sûreté, vivacité)
     * du protocole ne dépend PAS de la stratégie.
     */
    final class LeastContendedStrategy implements AttributionStrategy {
        @Override
        public int[] choose(int me, int n, Map<Integer, Integer> demand, RandomGenerator random) {
            List<Integer> forks = new ArrayList<>();
            for (int k = 0; k < n; k++) {
                forks.add(k);
            }
            int[] tieBreak = new int[n];
            for (int k = 0; k < n; k++) {
                tieBreak[k] = random.nextInt();
            }
            forks.sort(Comparator.<Integer>comparingInt(k -> demand.getOrDefault(k, 0)).thenComparingInt(k -> tieBreak[k]));
            return new int[] {forks.get(0), forks.get(1)};
        }
    }

    static AttributionStrategy byName(String name) {
        return switch (name) {
            case "ring" -> new RingStrategy();
            case "random" -> new RandomPairStrategy();
            case "least-contended" -> new LeastContendedStrategy();
            default -> throw new IllegalArgumentException("stratégie inconnue : " + name);
        };
    }
}
