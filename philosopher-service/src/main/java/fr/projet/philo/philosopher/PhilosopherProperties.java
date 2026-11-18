package fr.projet.philo.philosopher;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration d'une instance (préfixe "philosopher"). Chaque instance reçoit son propre id et son port.
 *
 * @param id          identifiant du philosophe
 * @param monitorUrl  URL de base du monitor-service
 * @param thinkMaxMs  durée maximale de réflexion (tirage uniforme dans [1, max])
 * @param eatMaxMs    durée maximale de repas
 * @param autostart   démarre la boucle au lancement (désactivé dans les tests)
 */
@ConfigurationProperties(prefix = "philosopher")
public record PhilosopherProperties(int id, String monitorUrl, long thinkMaxMs, long eatMaxMs, boolean autostart) {
}
