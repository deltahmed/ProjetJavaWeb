package fr.projet.philo.etape5;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Un seul service, deux rôles choisis par {@code graph.role} (MASTER ou WORKER). */
@SpringBootApplication
@EnableScheduling
public class GraphComputeApplication {
    public static void main(String[] args) {
        SpringApplication.run(GraphComputeApplication.class, args);
    }
}
