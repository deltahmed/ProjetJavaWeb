package fr.projet.philo.etape6;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(scanBasePackages = {"fr.projet.philo.etape6", "fr.projet.philo.etape5"})
@org.springframework.scheduling.annotation.EnableScheduling
@EnableConfigurationProperties(PhilosopherProperties.class)
public class PhilosopherApplication {
    public static void main(String[] args) {
        SpringApplication.run(PhilosopherApplication.class, args);
    }
}
