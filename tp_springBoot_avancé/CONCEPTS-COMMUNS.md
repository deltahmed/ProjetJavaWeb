# Concepts communs à tous les TP et au projet

## Spring Boot
- **Injection de dépendances (IoC)** : Spring crée les objets (*beans*) et les passe aux constructeurs (`public ClientController(RestTemplate rt)`). `@Component`, `@Service`, `@RestController`, `@Configuration` + `@Bean` déclarent des beans.
- **Auto-configuration** : selon les dépendances du classpath (starter-web ⇒ Tomcat + Jackson ; spring-kafka ⇒ `KafkaTemplate`), Spring Boot configure tout seul ; `application.yml`/`.properties` ajuste.
- **Configuration externe** : `${VARIABLE:défaut}` lit une variable d'environnement. Ainsi la même image tourne partout (ports, URLs, groupes Kafka changés par variables).
- **Starters** : dépendances « tout-en-un » (`spring-boot-starter-web`, `-actuator`, `-aop`).
- **Actuator** : endpoints d'exploitation (`/actuator/health`, `/actuator/circuitbreakers`, métriques Prometheus).
- **Profils** (`@Profile`) : activer des beans selon l'environnement (projet : `kafka`, variantes de verrou).

## Web et REST
HTTP (requête/réponse), verbes, codes de statut, JSON (Jackson), `@PathVariable`, `@RequestParam`, `@RequestBody`. Un service est **serveur** de ses clients et peut être **client** d'autres services (`RestTemplate`, `RestClient`).

## Concurrence dans un serveur web
Chaque requête est traitée par un **thread** ; plusieurs requêtes s'exécutent en parallèle sur les mêmes objets ⇒ état partagé à protéger (`synchronized`, `ReentrantLock`, `ConcurrentHashMap`, `AtomicInteger`). Threads **virtuels** (Java 21+) : threads légers adaptés aux appels bloquants.

## Maven
`pom.xml` : dépendances, plugins ; `spring-boot-starter-parent` fixe les versions compatibles ; `spring-boot-maven-plugin` produit un **jar exécutable** (`java -jar`). `mvn spring-boot:run` lance l'application, `mvn package` construit le jar, `-DskipTests` saute les tests.

## Docker
- **Image** (modèle, couches) / **conteneur** (instance en cours). **Dockerfile multi-stage** : compilation dans une image volumineuse, exécution dans une image minimale.
- **Réseau Docker** : les conteneurs d'un même réseau se joignent par **nom** (`http://produit-service:8080`) grâce au DNS interne. `-p hôte:conteneur` publie un port sur la machine.
- **Variables d'environnement** (`-e`) : configuration de l'application dans le conteneur.
- **Compose** : fichier YAML décrivant plusieurs conteneurs (`docker compose up -d`). Ici les TP utilisent `docker run` pour ne rien exiger de plus que Docker.
- Commandes : `docker ps`, `docker logs -f`, `docker exec -it`, `docker stop/start/rm`, `docker network ls`.

## Communication entre services
| Style | Exemple | Avantage | Inconvénient |
|---|---|---|---|
| Synchrone REST | TP2, TP5 | simple, réponse immédiate | couplage, pannes en cascade |
| Asynchrone par événements | TP3 Kafka | découplage, rejeu, plusieurs consommateurs | cohérence à terme, plus d'infrastructure |
| Découverte | TP4 Eureka | pas d'adresses en dur | un composant de plus |
| Résilience | TP5 Resilience4j | contient les pannes | à régler soigneusement |

## Systèmes distribués (fil rouge du projet)
Pas d'horloge globale (Lamport), exclusion mutuelle, interblocage (Coffman), famine, consensus (ZooKeeper/Raft), tolérance aux pannes, idempotence, livraison au moins une fois. Voir `projet-diner-philosophes/`.
