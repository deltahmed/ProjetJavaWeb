package fr.projet.philo.etape33.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AttributionStrategyTest {

    @Test
    void anneauDonneLaFourchetteDeGaucheEtDeDroite() {
        assertThat(new AttributionStrategy.RingStrategy().choose(4, 5, Map.of(), new Random(1))).containsExactly(4, 0);
    }

    @Test
    void aleatoireDonneDeuxFourchettesDistinctesDansLesBornes() {
        Random random = new Random(7);
        for (int i = 0; i < 500; i++) {
            int[] pair = new AttributionStrategy.RandomPairStrategy().choose(0, 5, Map.of(), random);
            assertThat(pair[0]).isNotEqualTo(pair[1]).isBetween(0, 4);
            assertThat(pair[1]).isBetween(0, 4);
        }
    }

    @Test
    void moinsDemandeesChoisitLesDeuxFourchettesLesMoinsConvoitees() {
        Map<Integer, Integer> demand = Map.of(0, 4, 1, 0, 2, 3, 3, 0, 4, 2);
        int[] pair = new AttributionStrategy.LeastContendedStrategy().choose(2, 5, demand, new Random(3));
        assertThat(pair).containsExactlyInAnyOrder(1, 3);
    }

    @Test
    void moinsDemandeesTireAuHasardEnCasDegalite() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        Random random = new Random(11);
        for (int i = 0; i < 200; i++) {
            int[] pair = new AttributionStrategy.LeastContendedStrategy().choose(0, 5, Map.of(), random);
            seen.add(java.util.Arrays.stream(pair).sorted().boxed().toList().toString());
        }
        assertThat(seen.size()).isGreaterThan(5);
    }

    @Test
    void parNomEtNomInconnu() {
        assertThat(AttributionStrategy.byName("ring")).isInstanceOf(AttributionStrategy.RingStrategy.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> AttributionStrategy.byName("x"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
