package com.example.commande;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class RestConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        // Le TP utilise "new RestTemplate()" (aucun timeout : un thread peut rester bloque indefiniment).
        // On met un timeout de lecture un peu plus long que celui du TimeLimiter (2 s) pour que ce soit
        // le TimeLimiter qui "coupe" en premier, tout en evitant de bloquer un thread a vie.
        return builder
                .setConnectTimeout(Duration.ofSeconds(3))
                .setReadTimeout(Duration.ofSeconds(15))
                .build();
    }
}
