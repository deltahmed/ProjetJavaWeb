package com.example.philo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

import java.util.Random;

/**
 * UN philosophe = UN microservice (lance 5 fois avec PHILO_ID=0..4).
 * Cycle : REFLECHIR -> ATTENDRE (appel REST bloquant au superviseur) -> MANGER -> FIN (le processus se termine).
 * Il n'a pas besoin de serveur web : il est seulement CLIENT HTTP du superviseur.
 */
@SpringBootApplication
public class PhilosopheApplication {

    private static final Logger log = LoggerFactory.getLogger(PhilosopheApplication.class);

    public static void main(String[] args) {
        new SpringApplication(PhilosopheApplication.class) {{ setWebApplicationType(WebApplicationType.NONE); }}.run(args);
    }

    @Bean
    CommandLineRunner vivre(ConfigurableApplicationContext ctx,
                            @Value("${philo.id}") int id,
                            @Value("${superviseur.url:http://localhost:8080}") String url) {
        return args -> {
            RestTemplate rest = new RestTemplate();
            Random random = new Random();
            log.info("Philosophe {} : REFLECHIR", id);
            Thread.sleep(500 + random.nextInt(2000));

            log.info("Philosophe {} : ATTENDRE (demande les fourchettes au superviseur)", id);
            rest.postForObject(url + "/demander/" + id, null, String.class);   // bloque jusqu'a l'autorisation

            log.info("Philosophe {} : MANGER", id);
            Thread.sleep(1000 + random.nextInt(1000));

            rest.postForObject(url + "/liberer/" + id, null, String.class);
            rest.postForObject(url + "/fin/" + id, null, String.class);
            log.info("Philosophe {} : FIN (se retire)", id);
            System.exit(SpringApplication.exit(ctx));
        };
    }
}
