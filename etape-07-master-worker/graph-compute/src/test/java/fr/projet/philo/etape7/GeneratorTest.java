package fr.projet.philo.etape7;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.etape7.graph.Graph;
import fr.projet.philo.etape7.graph.GraphGenerator;
import fr.projet.philo.etape7.graph.Sequential;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratorTest {

    @Test
    void erdosRenyiEstReproductibleEtAExactementMAretes() {
        Graph a = GraphGenerator.erdosRenyi(100, 500, new Random(3));
        Graph b = GraphGenerator.erdosRenyi(100, 500, new Random(3));
        assertThat(a.edges()).isEqualTo(500);
        assertThat(a.edgeList()).isEqualTo(b.edgeList());
    }

    @Test
    void barabasiAlbertCreeDesHubsDeFortDegreEntrant() {
        Graph g = GraphGenerator.barabasiAlbert(3000, 3, new Random(1));
        int[] in = Sequential.degrees(g).in();
        int max = java.util.Arrays.stream(in).max().orElse(0);
        double mean = (double) g.edges() / g.vertices();
        assertThat(max).as("loi de puissance : un hub très au-dessus de la moyenne").isGreaterThan((int) (10 * mean));
    }

    @Test
    void chargeUnFichierDAretes(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("g.txt");
        Files.writeString(f, "# commentaire\n0 1\n1 2\n\n2 0\n");
        Graph g = GraphGenerator.fromEdgeList(f);
        assertThat(g.vertices()).isEqualTo(3);
        assertThat(g.edges()).isEqualTo(3);
    }
}
