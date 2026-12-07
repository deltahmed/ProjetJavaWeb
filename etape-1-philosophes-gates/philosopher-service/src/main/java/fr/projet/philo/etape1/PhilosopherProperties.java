package fr.projet.philo.etape1;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration d'une instance (préfixe « philo »), alimentée par les variables d'environnement du docker-compose.
 *
 * @param id         identifiant du philosophe, ex. « P0 »
 * @param monitorUrl URL de base du moniteur
 * @param seed       graine du générateur aléatoire (reproductibilité) ; combinée à l'id pour différencier les philosophes
 * @param autostart  démarre la boucle au lancement (désactivé dans certains tests)
 * @param minThinkMs durées min/max de réflexion et de repas, en ms
 */
@ConfigurationProperties(prefix = "philo")
public record PhilosopherProperties(String id, String monitorUrl, long seed, boolean autostart,
                                    long minThinkMs, long maxThinkMs, long minEatMs, long maxEatMs) {
}
