package fr.projet.philo.etape5;

import static org.assertj.core.api.Assertions.assertThat;

import fr.projet.philo.etape5.graph.Graph;
import fr.projet.philo.etape5.graph.GraphGenerator;
import fr.projet.philo.etape5.graph.Sequential;
import fr.projet.philo.etape5.master.JobService;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Un worker tué ou lent ne fausse JAMAIS le résultat : relance, exécution spéculative, premier résultat gagnant. */
class FaultToleranceTest {

    private final Graph g = GraphGenerator.barabasiAlbert(400, 3, new Random(5));

    private JobService.Job job(LocalCluster c) {
        return c.service.create("degrees");
    }

    private void assertCorrect(LocalCluster c) {
        Sequential.Degrees expected = Sequential.degrees(g);
        assertThat(c.service.lastDegrees()[0]).containsExactly(expected.in());
        assertThat(c.service.lastDegrees()[1]).containsExactly(expected.out());
    }

    @Test
    void unWorkerTueLesTachesSontRelanceesSurUnAutreEtLeResultatEstJuste() throws Exception {
        try (LocalCluster c = new LocalCluster(3, 300, 10_000, 4)) {
            c.dead.put("w0", true);                             // w0 ne répond jamais
            JobService.Job j = job(c);
            c.service.degrees(j, g, 9);
            assertCorrect(c);
            assertThat(j.retries.get()).as("des tâches ont été relancées").isGreaterThan(0);
            assertThat(c.executed.get("w0").get()).isZero();
        }
    }

    @Test
    void unWorkerLentDeclencheLExecutionSpeculativeEtLeDoublonTardifEstIgnore() throws Exception {
        try (LocalCluster c = new LocalCluster(3, 10_000, 150, 4)) {
            c.delay.put("w1", 1500L);                           // w1 est très lent
            JobService.Job j = job(c);
            c.service.degrees(j, g, 9);
            assertCorrect(c);
            assertThat(j.speculative.get()).as("des copies spéculatives ont été lancées").isGreaterThan(0);
            org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(5))
                    .until(() -> j.lateDuplicates.get() > 0);   // les résultats tardifs de w1 sont ignorés
            assertCorrect(c);
        }
    }

    @Test
    void tousLesWorkersMortsLeJobEchoueProprement() {
        try (LocalCluster c = new LocalCluster(2, 200, 10_000, 2)) {
            c.dead.put("w0", true);
            c.dead.put("w1", true);
            JobService.Job j = job(c);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> c.service.degrees(j, g, 4))
                    .hasMessageContaining("abandonnée");
        }
    }
}
