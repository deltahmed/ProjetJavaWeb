package fr.projet.philo.etape5.graph;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

/**
 * Description reproductible d'un graphe : generator = er | ba | file. Le master reconstruit le graphe à partir
 * de la graine ; seules les partitions voyagent sur le réseau.
 */
public record GraphSpec(String generator, Integer n, Long m, Integer k, Long seed, String file) {

    /** Champs absents du JSON : valeurs par défaut (ex. « m » n'a pas de sens pour Barabási–Albert). */
    public GraphSpec {
        n = n == null ? 1000 : n;
        m = m == null ? 5L * n : m;
        k = k == null ? 3 : k;
        seed = seed == null ? 1L : seed;
    }

    public Graph build() throws IOException {
        Random random = new Random(seed);
        return switch (generator == null ? "er" : generator) {
            case "er" -> GraphGenerator.erdosRenyi(n, m, random);
            case "ba" -> GraphGenerator.barabasiAlbert(n, Math.max(1, k), random);
            case "file" -> GraphGenerator.fromEdgeList(Path.of(file));
            default -> throw new IllegalArgumentException("générateur inconnu : " + generator);
        };
    }
}
