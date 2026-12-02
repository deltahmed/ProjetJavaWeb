# TP4 — Enregistrement et découverte de services (Eureka)

**Sujet** : `sujet-tp4.pdf` (guide Spring « Service Registration and Discovery »). **Code** : `eureka-service/` (serveur, 8761), `eureka-client/` (client, 8080).

## Lancer
```bash
make tp4                      # serveur Eureka + 2 instances du client (8080 et 8081)
# Tableau de bord : http://localhost:8761  (application A-BOOTIFUL-CLIENT, 2 instances après ~30 s)
curl localhost:8080/service-instances/a-bootiful-client     # les instances connues d'Eureka
make down
```

## Problème résolu
Dans le TP5 l'URL du service client est écrite en dur (`http://localhost:8081`). Dans le cloud les instances apparaissent, disparaissent, changent d'IP et de port. Il faut un **annuaire dynamique**.

## Concepts
- **Service registry (registre)** : annuaire « nom du service → liste d'instances (IP, port) ». Ici **Netflix Eureka**.
- **Eureka Server** (`@EnableEurekaServer`) : le registre. Il ne s'enregistre pas lui-même (`register-with-eureka: false`, `fetch-registry: false`).
- **Eureka Client** (`spring-cloud-starter-netflix-eureka-client`, `@EnableDiscoveryClient`) : au démarrage il **s'enregistre** (nom = `spring.application.name`, host, port), envoie un **heartbeat** toutes les 30 s ; sans heartbeat l'instance est **retirée** (auto-guérison). Il télécharge aussi une copie locale du registre (rafraîchie périodiquement).
- **DiscoveryClient** : API Spring pour **chercher un service par son nom** (`getInstances("a-bootiful-client")`) au lieu d'une URL fixe.
- **Découverte côté client** : le client choisit lui-même l'instance. Avec plusieurs instances, un **répartiteur de charge** (Spring Cloud LoadBalancer, `@LoadBalanced RestTemplate` : `http://nom-du-service/...`) répartit les appels (round-robin).
- **Spring Cloud** : ensemble de projets (BOM `spring-cloud-dependencies`) à versionner avec la version de Spring Boot (ici Boot 3.3.x ↔ Cloud 2023.0.x).
- **Mode « self-preservation »** d'Eureka : si trop d'instances cessent leurs heartbeats d'un coup (panne réseau), le serveur arrête d'expulser pour éviter de vider le registre à tort. Le message rouge du tableau de bord est normal en démo.
- Docker : on active `prefer-ip-address` pour que les instances s'annoncent par leur IP (le hostname d'un conteneur n'est pas résolvable par les autres).

## Réponses types
- *Que se passe-t-il quand on lance une 2e instance du client ?* Elle s'enregistre sous le **même nom**, avec un autre port : l'application a deux instances dans Eureka ; `service-instances/a-bootiful-client` en retourne deux.
- *Que se passe-t-il quand on arrête une instance ?* Plus de heartbeat ⇒ expirée (quelques dizaines de secondes) ; avec un arrêt propre, elle se désenregistre.
- *Avantage ?* Plus d'adresses codées en dur, ajout/retrait d'instances sans reconfiguration, répartition de charge, tolérance aux pannes.
