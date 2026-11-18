package fr.projet.philo.philosopher.token;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** §4.4 : délais, indisponibilités et interruptions de communication. */
class TokenProtocolResilienceTest {

    @Test
    @DisplayName("PERTES : 30 % des demandes, jetons et accusés perdus + 30 % de jetons dupliqués : sûreté ET progression")
    void messagesPerdusEtDuplique() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            net.dropRequest = 0.3;
            net.dropToken = 0.3;
            net.dropAck = 0.3;
            net.duplicateToken = 0.3;
            int[] meals = net.run(10, SimulatedNetwork.anyTwo(5), 90, true);
            assertThat(meals).containsOnly(10);
            assertThat(net.violations.get()).isZero();
        }
    }

    @Test
    @DisplayName("DÉLAIS : messages retardés jusqu'à 100 ms (plus que la période de retransmission) : toujours correct")
    void delaisImportants() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            net.maxDelayMs = 100;
            int[] meals = net.run(8, SimulatedNetwork.ring(5), 90, true);
            assertThat(meals).containsOnly(8);
            assertThat(net.violations.get()).isZero();
        }
    }

    @Test
    @DisplayName("INDISPONIBILITÉ : un philosophe injoignable 1,5 s puis qui revient : les autres progressent, tout finit, rien de violé")
    void noeudTemporairementInjoignable() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(5)) {
            net.down.add(2);
            Executors.newSingleThreadScheduledExecutor().schedule(() -> net.down.remove(2), 1500, TimeUnit.MILLISECONDS);
            int[] meals = net.run(8, SimulatedNetwork.ring(5), 90, true);
            assertThat(meals).containsOnly(8);
            assertThat(net.violations.get()).isZero();
        }
    }

    @Test
    @DisplayName("LIMITE : un nœud définitivement injoignable qui détient un jeton bloque les demandeurs de cette fourchette (documenté)")
    void jetonPerduDefinitivement() throws Exception {
        try (SimulatedNetwork net = new SimulatedNetwork(3)) {
            net.down.add(1);   // P1 détient T1 et ne reviendra jamais
            Thread asker = new Thread(() -> {
                try {
                    net.nodes.get(0).acquire(0, 1); // a besoin de T1
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
            asker.start();
            asker.join(1500);
            assertThat(asker.isAlive()).as("P0 attend toujours : le jeton T1 est perdu").isTrue();
            assertThat(net.nodes.get(0).snapshot().state()).isEqualTo("WAITING");
            asker.interrupt();
        }
    }
}
