package fr.projet.philo.philosopher.token;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** §4.3 : demandes simultanées ; une fourchette n'est jamais utilisée par deux philosophes à la fois. */
class TokenProtocolConcurrencyTest {

    @Test
    @DisplayName("anneau de 5 philosophes, 30 repas chacun : aucune violation, tout le monde finit")
    void anneau() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            int[] meals = net.run(30, SimulatedNetwork.ring(5), 60, false);
            assertThat(meals).containsOnly(30);
            assertThat(net.violations.get()).isZero();
        }
    }

    @Test
    @DisplayName("paires QUELCONQUES (sans voisinage) pour 6 philosophes : aucune violation")
    void pairesQuelconques() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(6)) {
            int[] meals = net.run(30, SimulatedNetwork.anyTwo(6), 60, false);
            assertThat(meals).containsOnly(30);
            assertThat(net.violations.get()).isZero();
        }
    }

    @RepeatedTest(10)
    @DisplayName("tous affamés exactement au même instant (barrière) : pas d'interblocage")
    void toutLeMondeAFaimEnMemeTemps() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            int[] meals = net.run(3, SimulatedNetwork.ring(5), 30, true);
            assertThat(meals).containsOnly(3);
            assertThat(net.violations.get()).isZero();
        }
    }

    @RepeatedTest(5)
    @DisplayName("paires quelconques, tous en même temps, 8 philosophes : pas d'interblocage ni de violation")
    void paireAleatoiresSimultanees() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(8)) {
            int[] meals = net.run(5, SimulatedNetwork.anyTwo(8), 60, true);
            assertThat(meals).containsOnly(5);
            assertThat(net.violations.get()).isZero();
        }
    }

    @Test
    @DisplayName("ÉQUITÉ : en saturation, aucun philosophe n'est privé de repas (comparaison au plus servi)")
    void equite() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            int[] meals = net.run(40, SimulatedNetwork.ring(5), 60, true);
            assertThat(net.violations.get()).isZero();
            System.out.println("repas par philosophe : " + Arrays.toString(meals));
            // tous ont fait 40 repas : la propriété est l'absence de famine (la boucle ne se termine que si chacun est servi).
            assertThat(meals).containsOnly(40);
        }
    }
}
