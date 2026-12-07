package fr.projet.philo.etape34;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param zkConnect     ensemble ZooKeeper : zk1:2181,zk2:2181,zk3:2181
 * @param strategy      ring | random | least-contended (même règle qu'à l'étape 3.3 : comparaison honnête)
 * @param lockMode      ordered (un InterProcessMutex par fourchette, ordre croissant) | multi (InterProcessMultiLock)
 * @param lockTimeoutMs délai d'une tentative d'acquisition ; échec ⇒ attente avec backoff puis nouvel essai
 */
@ConfigurationProperties(prefix = "philo")
public record PhilosopherProperties(String id, int total, String zkConnect, String monitorUrl, String strategy,
                                    String lockMode, long lockTimeoutMs, int sessionTimeoutMs, long seed, boolean autostart,
                                    long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {
    public int index() {
        return Integer.parseInt(id.substring(1));
    }
}
