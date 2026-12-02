package com.example.philo;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Philosophes - version CENTRALISEE avec Kafka.
 *
 * Un ARBITRE (serveur) possede l'etat des fourchettes. Les philosophes communiquent
 * uniquement par messages :
 *   philo-demandes       : "<i>:DEMANDE" ou "<i>:LIBERATION"   (philosophe -> arbitre)
 *   philo-autorisations  : "<i>"                               (arbitre -> philosophe)
 *
 * Les deux topics n'ont qu'UNE partition : Kafka garantit l'ordre des messages au sein d'une
 * partition, donc l'arbitre traite les demandes dans un ordre total, sans verrou distribue.
 * L'arbitre accorde les deux fourchettes d'un coup (tout ou rien) : pas d'interblocage.
 */
@SpringBootApplication
public class PhilosophesApplication {

    public static final String DEMANDES = "philo-demandes";
    public static final String AUTORISATIONS = "philo-autorisations";

    public static void main(String[] args) {
        SpringApplication.run(PhilosophesApplication.class, args);
    }

    @Bean
    public NewTopic demandes() {
        return TopicBuilder.name(DEMANDES).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic autorisations() {
        return TopicBuilder.name(AUTORISATIONS).partitions(1).replicas(1).build();
    }
}
