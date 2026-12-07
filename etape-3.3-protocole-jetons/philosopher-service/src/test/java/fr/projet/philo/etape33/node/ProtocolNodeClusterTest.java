package fr.projet.philo.etape33.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.commun.InvariantChecker;
import fr.projet.philo.etape33.protocol.AttributionStrategy;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Cinq vrais nœuds (acteurs + threads) sur un transport en mémoire. La trace complète est vérifiée par
 * {@link InvariantChecker} : aucune fourchette jamais utilisée par deux philosophes en même temps.
 */
@Tag("concurrence")
class ProtocolNodeClusterTest {

    @Test
    void tousAffamesEnMemeTempsToutLeMondeMangeSansViolation() {
        try (LocalCluster cluster = new LocalCluster(5, new AttributionStrategy.LeastContendedStrategy(), 100, 0)) {
            cluster.start();
            await().atMost(Duration.ofSeconds(30)).until(() -> IntStream.range(0, 5).allMatch(i -> cluster.meals(i) >= 15));
            assertThat(InvariantChecker.safetyViolations(cluster.events)).isEmpty();
            assertThat(InvariantChecker.jainIndex(InvariantChecker.meals(cluster.events).values())).isGreaterThan(0.85);
        }
    }

    @Test
    void anneauEtAleatoireRestentCorrects() {
        for (AttributionStrategy strategy : new AttributionStrategy[] {new AttributionStrategy.RingStrategy(),
                new AttributionStrategy.RandomPairStrategy()}) {
            try (LocalCluster cluster = new LocalCluster(5, strategy, 100, 0)) {
                cluster.start();
                await().atMost(Duration.ofSeconds(30)).until(() -> IntStream.range(0, 5).allMatch(i -> cluster.meals(i) >= 10));
                assertThat(InvariantChecker.safetyViolations(cluster.events)).isEmpty();
            }
        }
    }

    @Test
    void avecPerteDe20PourCentDesMessagesLesRetransmissionsRetablissentLaVivacite() {
        try (LocalCluster cluster = new LocalCluster(5, new AttributionStrategy.LeastContendedStrategy(), 50, 0.2)) {
            cluster.start();
            await().atMost(Duration.ofSeconds(60)).until(() -> IntStream.range(0, 5).allMatch(i -> cluster.meals(i) >= 8));
            assertThat(InvariantChecker.safetyViolations(cluster.events)).isEmpty();
        }
    }

    @Test
    void unPhilosopheEnPauseNeBloquePasLesAutresCarIlContinueDeRelayerLesJetons() {
        try (LocalCluster cluster = new LocalCluster(5, new AttributionStrategy.LeastContendedStrategy(), 100, 0)) {
            cluster.philosophers.get(2).pause();                 // P2 ne mange plus mais son nœud répond toujours
            cluster.start();
            await().atMost(Duration.ofSeconds(30)).until(() ->
                    IntStream.range(0, 5).filter(i -> i != 2).allMatch(i -> cluster.meals(i) >= 10));
            assertThat(cluster.meals(2)).isZero();
            assertThat(InvariantChecker.safetyViolations(cluster.events)).isEmpty();
        }
    }

    /**
     * LIMITE ASSUMÉE (docs/etape-3.3.md, « Limites ») : si un nœud qui DÉTIENT un jeton tombe pour de bon, ce jeton est perdu et
     * ses demandeurs attendent indéfiniment — la sûreté tient, la vivacité non. Test nommé « Limite » : il montre la limite.
     */
    @Test
    void limiteLeNoeudEnPanneQuiDetientUnJetonFaitPerdreLaViviciteMaisPasLaSurete() throws Exception {
        try (LocalCluster cluster = new LocalCluster(5, new AttributionStrategy.RingStrategy(), 50, 0)) {
            cluster.down.put(2, true);                           // P2 tombe dès le départ avec le jeton de F2
            cluster.start();
            Thread.sleep(2000);
            // P1 (paire {1,2}) et P2 (paire {2,3}) ne peuvent jamais obtenir le jeton 2 ; les autres sont gênés ensuite
            assertThat(cluster.meals(1)).isZero();
            assertThat(InvariantChecker.safetyViolations(cluster.events)).isEmpty();
        }
    }
}
