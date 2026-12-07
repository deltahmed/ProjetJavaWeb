package fr.projet.philo.etape7;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.etape7.graph.Graph;
import fr.projet.philo.etape7.graph.GraphGenerator;
import fr.projet.philo.etape7.graph.Sequential;
import java.util.Map;
import java.util.Random;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Test;

/** Test PAR PROPRIÉTÉS (jqwik) : le BFS parallèle par niveaux donne la même distance que le BFS séquentiel, sur 200 graphes aléatoires. */
class ReachCorrectnessTest {

    @Property(tries = 200)
    void bfsParallelEgaleBfsSequentiel(@ForAll @IntRange(min = 2, max = 60) int n, @ForAll @IntRange(min = 0, max = 200) int m,
                                       @ForAll long seed, @ForAll @IntRange(min = 1, max = 6) int partitions) throws Exception {
        Graph g = GraphGenerator.erdosRenyi(n, m, new Random(seed));
        int s = (int) Math.floorMod(seed, (long) n);
        int t = (int) Math.floorMod(seed / 7, (long) n);
        try (LocalCluster cluster = new LocalCluster(3, 5000, 5000, 3)) {
            var job = cluster.service.create("reach");
            Map<String, Object> r = cluster.service.reach(job, g, s, t, partitions);
            int expected = Sequential.distance(g, s, t);
            assertThat(r.get("distance")).isEqualTo(expected);
            assertThat(r.get("reachable")).isEqualTo(expected >= 0);
            if (expected > 0) {
                assertThat(r.get("supersteps")).isEqualTo(expected);      // super-étapes = distance
            }
        }
    }

    @Test
    void sommetInaccessibleLaFrontiereSeVideEtOnRepondNon() throws Exception {
        Graph g = new Graph(5, java.util.List.of(new Graph.Edge(0, 1), new Graph.Edge(1, 2), new Graph.Edge(3, 4)));
        try (LocalCluster cluster = new LocalCluster(2, 5000, 5000, 3)) {
            var job = cluster.service.create("reach");
            assertThat(cluster.service.reach(job, g, 0, 4, 3).get("reachable")).isEqualTo(false);
            assertThat(cluster.service.reach(job, g, 0, 2, 3).get("distance")).isEqualTo(2);
        }
    }
}
