package fr.projet.philo.etape33;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param id           identifiant « P3 »
 * @param total        nombre N de philosophes (= nombre de jetons)
 * @param peers        URL de base de TOUS les philosophes, indexées par id (le mien inclus) : PEERS=http://philosopher-0:8080,…
 * @param strategy     ring | random | least-contended (règle d'attribution des deux fourchettes)
 * @param retransmitMs période de retransmission des demandes et des jetons non acquittés
 * @param maxRetries   tentatives par envoi HTTP (Resilience4j)
 */
@ConfigurationProperties(prefix = "philo")
public record PhilosopherProperties(String id, int total, List<String> peers, String monitorUrl, String strategy, long seed,
                                    boolean autostart, long retransmitMs, int maxRetries,
                                    long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {

    public int index() {
        return Integer.parseInt(id.substring(1));
    }
}
