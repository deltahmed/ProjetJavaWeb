package com.example.commandes;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;

@SpringBootApplication
public class CommandesApplication {

    public static final String TOPIC = "commandes-creees";

    public static void main(String[] args) {
        SpringApplication.run(CommandesApplication.class, args);
    }

    // Cree le topic au demarrage s'il n'existe pas : 3 partitions, 1 replica (un seul broker).
    @Bean
    public NewTopic commandesCreees() {
        return TopicBuilder.name(TOPIC).partitions(3).replicas(1).build();
    }
}
