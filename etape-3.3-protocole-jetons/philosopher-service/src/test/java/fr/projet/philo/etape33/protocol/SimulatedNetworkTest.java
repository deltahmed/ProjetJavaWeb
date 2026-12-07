package fr.projet.philo.etape33.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Exécutions complètes de 5 moteurs sur un réseau simulé hostile (pertes, doublons, désordre). La sûreté est vérifiée
 * après chaque pas ; la vivacité : tout le monde finit ses repas (les retransmissions rattrapent les pertes).
 */
class SimulatedNetworkTest {

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10})
    void reseauFiableToutLeMondeMangeSansViolation(long seed) {
        SimulatedNetwork net = new SimulatedNetwork(5, seed, 0, 0);
        net.everyoneWantsToEat(10);
        run(net);
        assertThat(net.mealsDone.values()).containsOnly(10);
    }

    @ParameterizedTest
    @ValueSource(longs = {11, 12, 13, 14, 15, 16, 17, 18, 19, 20})
    void reseauAvecPertesDoublonsEtDesordreLaSuretéTientEtLaVivaciteRevient(long seed) {
        SimulatedNetwork net = new SimulatedNetwork(5, seed, 0.2, 0.2);
        net.everyoneWantsToEat(8);
        run(net);
        assertThat(net.mealsDone.values()).containsOnly(8);
    }

    @Test
    void equiteTousLesPhilosophesMangentLeMemeNombreDeFoisEnUneExecutionLongue() {
        SimulatedNetwork net = new SimulatedNetwork(5, 99, 0.1, 0.1);
        net.everyoneWantsToEat(40);
        run(net);
        assertThat(IntStream.range(0, 5).map(net.mealsDone::get)).containsOnly(40);
    }

    private static void run(SimulatedNetwork net) {
        while (!net.finished()) {
            net.tick();
            assertThat(net.steps).as("pas de progression : interblocage ou famine ?").isLessThan(2_000_000);
        }
    }
}
