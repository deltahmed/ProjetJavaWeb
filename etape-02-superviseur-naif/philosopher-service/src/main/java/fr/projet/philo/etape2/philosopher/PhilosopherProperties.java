package fr.projet.philo.etape2.philosopher;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param id               identifiant, ex. « P2 » (l'indice 2 donne les fourchettes 2 et 3)
 * @param total            nombre N de philosophes (= nombre de fourchettes)
 * @param monitorUrl       URL du moniteur
 * @param supervisorUrl    URL du superviseur
 * @param delayBetweenForksMs pause entre la prise de la 1re et de la 2e fourchette : l'élargir rend l'interblocage reproductible
 * @param pollMs           délai entre deux interrogations d'une fourchette occupée
 */
@ConfigurationProperties(prefix = "philo")
public record PhilosopherProperties(String id, int total, String monitorUrl, String supervisorUrl, long seed,
                                    boolean autostart, long delayBetweenForksMs, long pollMs,
                                    long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {

    /** Indice numérique du philosophe : « P3 » → 3. */
    public int index() {
        return Integer.parseInt(id.substring(1));
    }

    /** Fourchette gauche = i. */
    public int leftFork() {
        return index();
    }

    /** Fourchette droite = (i+1) mod N. */
    public int rightFork() {
        return (index() + 1) % total;
    }
}
