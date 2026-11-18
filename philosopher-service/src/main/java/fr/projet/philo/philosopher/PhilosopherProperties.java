package fr.projet.philo.philosopher;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration d'une instance (préfixe "philosopher"). Chaque instance reçoit son propre id et son port.
 *
 * @param id          identifiant du philosophe
 * @param monitorUrl  URL de base du monitor-service
 * @param thinkMaxMs  durée maximale de réflexion (tirage uniforme dans [1, max])
 * @param eatMaxMs    durée maximale de repas
 * @param autostart   démarre la boucle au lancement (désactivé dans les tests)
 * @param mode        none | supervisor-naive | supervisor-pair | token | zookeeper (choisit le ForkAccess)
 * @param total       nombre N de philosophes (= nombre de fourchettes)
 * @param supervisorUrl URL du superviseur (étapes 2-3)
 * @param betweenForksMs pause entre la 1re et la 2e fourchette (rend l'interblocage reproductible)
 * @param peers       URL de base de tous les philosophes, indexées par id (étape 4)
 * @param retransmitMs période de retransmission des demandes (étape 4)
 * @param zookeeperConnect adresse ZooKeeper (étape 5)
 * @param pairRule    ring (la mienne + celle du voisin) | random (deux fourchettes quelconques), étapes 4-5
 */
@ConfigurationProperties(prefix = "philosopher")
public record PhilosopherProperties(int id, String monitorUrl, long thinkMaxMs, long eatMaxMs, boolean autostart,
                                    String mode, int total, String supervisorUrl, long betweenForksMs,
                                    List<String> peers, long retransmitMs, String zookeeperConnect, String pairRule) {

    /** Les deux fourchettes du philosophe : la sienne et celle de son voisin (anneau). */
    public int firstFork() {
        return id;
    }

    public int secondFork() {
        return (id + 1) % total;
    }
}
