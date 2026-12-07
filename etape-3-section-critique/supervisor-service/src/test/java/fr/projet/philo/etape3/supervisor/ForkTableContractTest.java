package fr.projet.philo.etape3.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Contrat commun aux trois implémentations, en mono-thread (la différence apparaît seulement en concurrence). */
class ForkTableContractTest {

    static Stream<Arguments> tables() {
        return Stream.of(
                Arguments.of(Named.of("sans-verrou", (Supplier<ForkTable>) () -> new UnsafeForkTable(5, 0))),
                Arguments.of(Named.of("avec-verrou", (Supplier<ForkTable>) () -> new LockedForkTable(5, 0, 500))),
                Arguments.of(Named.of("equitable", (Supplier<ForkTable>) () -> new FairForkTable(5, 5000, Clock.systemUTC()))));
    }

    @ParameterizedTest
    @MethodSource("tables")
    void accordeLaPaireSiLesDeuxFourchettesSontLibres(Supplier<ForkTable> factory) {
        ForkTable table = factory.get();
        assertThat(table.acquirePair("P2")).isTrue();
        assertThat(table.snapshot()).containsEntry(2, "P2").containsEntry(3, "P2").hasSize(2);
        table.checkInvariants();
    }

    @ParameterizedTest
    @MethodSource("tables")
    void refuseSiUneFourchetteEstPriseParLeVoisin(Supplier<ForkTable> factory) {
        ForkTable table = factory.get();
        table.acquirePair("P1");                        // détient 1 et 2
        assertThat(table.acquirePair("P0")).isFalse();  // veut 0 et 1
        assertThat(table.acquirePair("P2")).isFalse();  // veut 2 et 3
    }

    @ParameterizedTest
    @MethodSource("tables")
    void laLiberationRendLaPaireEtNeVolePasCelleDunAutre(Supplier<ForkTable> factory) {
        ForkTable table = factory.get();
        table.acquirePair("P1");
        table.releasePair("P0");                        // P0 ne détient rien : sans effet
        assertThat(table.snapshot()).hasSize(2);
        table.releasePair("P1");
        assertThat(table.snapshot()).isEmpty();
        assertThat(table.acquirePair("P0")).isTrue();
    }

    @ParameterizedTest
    @MethodSource("tables")
    void pasDinterblocageChaquePhilosopheDemandeUneSeulePaire(Supplier<ForkTable> factory) {
        ForkTable table = factory.get();
        int granted = 0;
        for (int i = 0; i < 5; i++) {
            if (table.acquirePair("P" + i)) {
                granted++;
            }
        }
        // Au plus 2 sur 5 (la variante équitable est plus prudente : elle respecte la file). Jamais 0 : le premier passe.
        assertThat(granted).isBetween(1, 2);
        table.checkInvariants();
    }
}
