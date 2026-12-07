package fr.projet.philo.etape5;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.etape5.graph.Graph;
import fr.projet.philo.etape5.graph.GraphGenerator;
import fr.projet.philo.etape5.graph.Sequential;
import fr.projet.philo.etape5.master.JobService;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** ABSENCE DE DOUBLE COMPTAGE : les degrés distribués égalent EXACTEMENT le calcul séquentiel. */
class DegreesCorrectnessTest {

    private static void assertSameAsSequential(LocalCluster cluster, Graph g, int partitions) throws Exception {
        cluster.service.degrees(cluster.service.create("degrees"), g, partitions);
        int[][] distributed = cluster.service.lastDegrees();
        Sequential.Degrees expected = Sequential.degrees(g);
        assertThat(distributed[0]).as("degrés entrants").containsExactly(expected.in());
        assertThat(distributed[1]).as("degrés sortants").containsExactly(expected.out());
        assertThat(java.util.Arrays.stream(distributed[0]).sum()).isEqualTo((int) g.edges());   // chaque arête comptée une fois
    }

    @ParameterizedTest
    @CsvSource({"er,200,1500,1,1", "er,500,4000,1,7", "ba,300,0,3,3", "ba,1000,0,2,11"})
    void degresDistribuesEgalentSequentielPourToutNombreDePartitions(String gen, int n, long m, int k, long seed) throws Exception {
        Graph g = gen.equals("er") ? GraphGenerator.erdosRenyi(n, m, new Random(seed))
                : GraphGenerator.barabasiAlbert(n, k, new Random(seed));
        try (LocalCluster cluster = new LocalCluster(4, 5000, 5000, 3)) {
            for (int partitions : List.of(1, 2, 3, 7, 16)) {
                assertSameAsSequential(cluster, g, partitions);
            }
        }
    }

    @Test
    void areteQuiTraverseDeuxPartitionsEstComptee_UneSeuleFois() throws Exception {
        Graph g = new Graph(4, List.of(new Graph.Edge(0, 1), new Graph.Edge(0, 1), new Graph.Edge(3, 0), new Graph.Edge(1, 2)));
        try (LocalCluster cluster = new LocalCluster(2, 5000, 5000, 3)) {
            assertSameAsSequential(cluster, g, 2);        // 0→1 : propriétaire de 0 ≠ propriétaire de 1
        }
    }
}
