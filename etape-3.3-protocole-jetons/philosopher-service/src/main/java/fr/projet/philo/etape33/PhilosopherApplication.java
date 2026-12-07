package fr.projet.philo.etape33;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PhilosopherProperties.class)
public class PhilosopherApplication {
    public static void main(String[] args) {
        SpringApplication.run(PhilosopherApplication.class, args);
    }
}
