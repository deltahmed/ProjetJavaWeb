package com.example.client;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

@SpringBootApplication
public class ClientApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClientApplication.class, args);
    }

    // Le client HTTP de Spring : client-service est ici un CLIENT HTTP de produit-service.
    @Bean
    RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
