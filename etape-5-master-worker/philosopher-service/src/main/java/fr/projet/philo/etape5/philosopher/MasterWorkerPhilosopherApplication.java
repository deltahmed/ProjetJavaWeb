package fr.projet.philo.etape5.philosopher;

import fr.projet.philo.etape33.PhilosopherProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Chaque service est un PHILOSOPHE complet (protocole à jetons de l'étape 3.3) qui tient en plus un rôle dans le calcul
 * sur graphe, choisi par {@code graph.role} : un philosophe est MASTER, les autres sont WORKERS.
 */
@SpringBootApplication(scanBasePackages = {"fr.projet.philo.etape33", "fr.projet.philo.etape5"})
@EnableConfigurationProperties(PhilosopherProperties.class)
@EnableScheduling
public class MasterWorkerPhilosopherApplication {
    public static void main(String[] args) {
        SpringApplication.run(MasterWorkerPhilosopherApplication.class, args);
    }
}
