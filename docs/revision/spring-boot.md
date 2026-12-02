# Spring Boot 4 et Java 25

## Définition
Framework d'applications Java à auto-configuration.

## Intuition
Microservices rapides à écrire : contrôleurs REST, configuration externe, Actuator.

## Dans notre projet
Chaque module est une application Boot ; `@ConfigurationProperties` (records), profils, `@SpringBootTest` + MockMvc.

## Fonctionnement interne (grandes lignes)
Auto-configuration conditionnelle, injection de dépendances, serveur Tomcat embarqué.

## Alternatives
Quarkus, Micronaut, Javalin.

## Limites
Contextes de test coûteux ; plusieurs application.properties sur un classpath masqués.

## Auto-évaluation
1. À quoi sert un profil Spring ?
2. Pourquoi @DirtiesContext ?
3. Pourquoi des records pour la configuration ?
