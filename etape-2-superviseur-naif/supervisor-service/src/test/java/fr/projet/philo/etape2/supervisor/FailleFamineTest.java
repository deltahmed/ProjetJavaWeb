package fr.projet.philo.etape2.supervisor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * FAILLE 4 — FAMINE. Le superviseur n'a aucune file d'attente : une demande refusée est « oubliée ». Un philosophe
 * rapide qui libère puis redemande aussitôt passe TOUJOURS devant un philosophe lent qui interroge entre-temps.
 * Scénario déterministe sur 1000 tours : le lent n'obtient jamais la fourchette.
 */
class FailleFamineTest {

    @Test
    void unPhilosopheLentEstSystematiquementDevance() {
        NaiveForkTable table = new NaiveForkTable(0);
        int slowWins = 0;
        int fastWins = 0;
        assertThat(table.acquire(0, "RAPIDE")).isTrue();
        for (int tour = 0; tour < 1000; tour++) {
            assertThat(table.acquire(0, "LENT")).isFalse();   // le lent est refusé : sa demande n'est mémorisée nulle part
            table.release(0, "RAPIDE");
            if (table.acquire(0, "RAPIDE")) {                 // le rapide redemande avant que le lent ne repasse
                fastWins++;
            } else if (table.acquire(0, "LENT")) {
                slowWins++;
            }
        }
        assertThat(slowWins).isZero();
        assertThat(fastWins).isEqualTo(1000);
    }
}
