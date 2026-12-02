# Réponses aux TP (Resilience4j, Eureka, Kafka)

> Remarque : le code a été écrit avec soin mais **n'a pas pu être compilé ni exécuté** dans mon environnement
> (pas d'accès à Maven Central). Les comportements décrits ci-dessous sont ceux attendus d'après le
> fonctionnement de Spring Boot 3.3 / Resilience4j 2.2 / Spring Kafka 3.2 ; vérifiez-les en lançant les services.
> Prérequis : Java 17+, Maven, Docker.

---------------------------------------------------------------------------------------------------

# TP A – Résilience des microservices (`tp1-resilience4j/`)

Lancement : `mvn spring-boot:run` dans `service-client` (8081) puis dans `service-commande` (8080).

## 1. Architecture – impact de l'arrêt du service Client
`service-commande` appelle `service-client` en HTTP **synchrone**. Si le client s'arrête, chaque appel à
`/commandes/{id}` échoue : la panne se **propage** (panne en cascade).

## 4. Provoquer une panne
1. L'appel renvoie une **erreur HTTP 500** (page d'erreur Spring « Internal Server Error »).
2. Exception : `org.springframework.web.client.ResourceAccessException: I/O error on GET request for
   "http://localhost:8081/clients/1": Connection refused` (cause : `java.net.ConnectException`).
3. Non : `service-commande` est vivant mais ne peut pas construire sa réponse sans le client.
4. Non, ce n'est pas souhaitable : un service secondaire (ici le nom du client) ne doit pas rendre
   indisponible toute la fonctionnalité. D'où l'architecture résiliente.

## 5. Fallback (version intermédiaire du code)
```java
@CircuitBreaker(name = "clientService", fallbackMethod = "clientFallback")
@GetMapping("/{id}")
public String getCommande(@PathVariable Long id) { ... }

public String clientFallback(Long id, Throwable exception) {
    return "Service Client indisponible. Commande " + id + " traitée en mode dégradé.";
}
```
(nécessite aussi `spring-boot-starter-aop` dans le pom, sinon les annotations sont ignorées.)
1. Non, plus d'erreur 500.
2. `Service Client indisponible. Commande 10 traitée en mode dégradé.` (HTTP 200).
3. Le service **dégrade** sa réponse au lieu de tomber : l'appelant reçoit une réponse exploitable
   (valeur par défaut, cache…), la panne est **contenue** et ne se propage plus.

## 6. Retry
1. **3 tentatives** (`max-attempts: 3`, la 1re tentative comptant dans les 3).
2. ≈ **2 secondes** : tentative 1 → attente 1 s → tentative 2 → attente 1 s → tentative 3 → fallback
   (le « connection refused » lui-même est instantané).
3. Utile pour les pannes **transitoires** (réseau, redémarrage, pic de charge) : un nouvel essai réussit souvent.

> ⚠️ Piège d'ordre des aspects. Resilience4j les empile ainsi : `Retry( CircuitBreaker( TimeLimiter( appel ) ) )`.
> Avec le code littéral du sujet (fallback sur `@CircuitBreaker`), le fallback transforme l'erreur en succès
> **avant** que Retry ne la voie : il n'y aurait alors **qu'une seule tentative**. Dans mon code final, le
> fallback est donc placé sur `@Retry` (l'aspect le plus externe) pour que les 3 tentatives aient lieu.

Attention (effet d'amplification) : si le service est totalement HS, 3 tentatives = 3× plus de requêtes inutiles.

## 7. Circuit Breaker
Config : fenêtre glissante de 5 appels, seuil d'échec 50 %, 10 s en OPEN, 2 appels de test en HALF_OPEN.
> J'ai ajouté `minimum-number-of-calls: 5` : sa valeur par défaut est **100**, donc avec la seule config du sujet le
> circuit ne s'ouvrirait qu'après 100 appels.

Observer : `GET http://localhost:8080/actuator/circuitbreakers` et les logs (`DEBUG io.github.resilience4j`).

1. États : **CLOSED** (normal, appels passent), **OPEN** (appels bloqués), **HALF_OPEN** (test de reprise).
   (+ états spéciaux DISABLED / FORCED_OPEN.)
2. Il passe à OPEN quand le **taux d'échec** dans la fenêtre dépasse le seuil (≥ 50 % des 5 derniers appels).
3. En OPEN, les appels sont **rejetés immédiatement** (`CallNotPermittedException`, sans contacter le service) ;
   le fallback répond aussitôt → pas de requêtes inutiles, temps de réponse très court, le service distant
   peut récupérer.
4. HALF_OPEN laisse passer quelques appels d'essai (2 ici) pour **tester si le service est revenu** :
   succès → CLOSED ; échec → de nouveau OPEN. Sans cet état, on ne saurait jamais quand refermer le circuit.
5. `wait-duration-in-open-state` = durée (10 s) passée en OPEN avant le passage automatique en HALF_OPEN.

## 8. Service lent (`client.delay-ms=10000`, ex. `CLIENT_DELAY_MS=10000 mvn spring-boot:run`)
1. Sans protection, l'appel met **10 s** à répondre : l'utilisateur attend, rien n'échoue.
2. Avec plusieurs appels simultanés, chacun occupe un thread de Tomcat pendant 10 s.
3. Si les appels arrivent plus vite qu'ils ne se terminent, les threads (200 par défaut) s'épuisent : `service-commande`
   devient lui-même lent/indisponible pour **toutes** ses routes. Une lenteur est plus dangereuse qu'une panne franche.

## 9. Timeout (TimeLimiter)
- `@TimeLimiter` ne fonctionne que sur un type **asynchrone** (`CompletableFuture`) : mon contrôleur
  retourne donc `CompletableFuture<String>`.
- Résultat : après **2 s** → `TimeoutException` → compté comme un échec → retry/CB/fallback. Le client n'attend plus 10 s.
- Comparaison : avant, 10 s d'attente et threads bloqués ; maintenant ≈ 2 s (×3 tentatives avec Retry) puis réponse
  dégradée, et le Circuit Breaker finit par s'ouvrir donc les appels suivants sont instantanés.
- Limite : `cancel-running-future: true` annule le Future mais ne garantit pas d'interrompre l'I/O bloquante ;
  c'est pourquoi `RestTemplate` a aussi un `readTimeout`.

## 10. Combinaison – scénarios attendus
| Scénario | Comportement |
|---|---|
| Client OK | réponse normale, CB CLOSED |
| Client arrêté, premiers appels | 3 tentatives (≈ 2 s) puis fallback ; échecs comptés dans la fenêtre |
| Après ≥ 3 échecs sur 5 | CB OPEN : fallback **immédiat** (pas de Retry : `CallNotPermittedException` ignorée) |
| 10 s plus tard | HALF_OPEN : 2 appels de test |
| Client redémarré | tests réussis → CLOSED ; sinon retour à OPEN |
| Client lent (10 s) | timeout à 2 s, mêmes mécanismes que ci-dessus |

## Application – philosophes résilients
- **Fourchette indisponible / philosophe très lent** : l'arbitre ne doit jamais attendre indéfiniment. On attache un
  **timeout à la possession** d'une fourchette (un *bail* / lease) : passé le délai, la fourchette est **récupérée** et le
  philosophe est considéré en panne.
- **Circuit Breaker par philosophe/fourchette** : après plusieurs timeouts, on les écarte (OPEN) ; les voisins
  continuent à manger ; HALF_OPEN pour les réintégrer.
- **Fallback** : un philosophe qui n'obtient pas ses fourchettes repasse à « penser » au lieu de rester bloqué.
- **Retry avec délai aléatoire** (backoff) pour éviter la famine ; **tout-ou-rien** (acquérir les deux fourchettes d'un
  coup) ou **ordre global** (toujours la fourchette de plus petit numéro d'abord) pour éviter l'interblocage.
- **Bulkhead** : limiter à N−1 philosophes simultanément « affamés ».

---------------------------------------------------------------------------------------------------

# TP B – Service registration & discovery (`tp2-eureka/`)

Lancement : `eureka-service` (8761) d'abord, puis `eureka-client` (8080). Ouvrir http://localhost:8761 (tableau de
bord Eureka : l'application `A-BOOTIFUL-CLIENT` apparaît), puis http://localhost:8080/service-instances/a-bootiful-client.

## Compréhension
- **Problème résolu** : dans le TP Resilience4j, l'adresse `http://localhost:8081` est écrite en dur. Dans le cloud,
  les instances apparaissent/disparaissent, changent d'IP et de port : on a besoin d'un **annuaire dynamique**.
- **Eureka Server** (`@EnableEurekaServer`) : le registre. Il ne s'enregistre pas lui-même
  (`register-with-eureka: false`, `fetch-registry: false`).
- **Eureka Client** (`spring-cloud-starter-netflix-eureka-client`) : au démarrage, le service s'**enregistre**
  (nom = `spring.application.name`, hôte, port), puis envoie des **heartbeats** toutes les 30 s ; sans heartbeat pendant
  90 s, l'instance est retirée du registre. Il **télécharge** aussi le registre et le met en cache (rafraîchi toutes les 30 s).
- **`DiscoveryClient`** : API Spring qui permet de demander « donne-moi les instances de `a-bootiful-client` ».
- **Côté consommateur** (en pratique) : un `@LoadBalanced RestTemplate` permet d'appeler
  `http://service-client/clients/1` ; le nom est résolu via Eureka et la charge répartie entre les instances. On pourrait
  ainsi remplacer l'URL en dur du TP Resilience4j.
- **Expérience conseillée** : lancer une 2e instance (`--server.port=8081`) → deux instances sous le même nom ;
  l'arrêter → disparaît du registre après expiration des heartbeats.
- Le tableau de bord affiche un avertissement « emergency / self-preservation » en dev : normal avec peu d'instances.

---------------------------------------------------------------------------------------------------

# TP C – Kafka et Spring Boot (`tp3-kafka/`)

Détails du fonctionnement de Kafka : voir `KAFKA.md`.

## 1.1 Installation avec Docker
```
cd tp3-kafka
docker compose up -d
docker ps          # conteneurs : kafka (9092) et kafka-ui (http://localhost:8090)
```
`docker-compose.yml` : un broker Kafka en mode **KRaft** (sans ZooKeeper), 3 partitions par défaut, plus Kafka UI.

## 1.2 Architecture globale
```
 Client HTTP ──POST /commandes──▶ ┌────────────────┐
                                  │ commandes :8082│ (producteur)
                                  └───────┬────────┘
                                          │ publie
                                          ▼
                 ┌──────────────── Kafka (localhost:9092) ───────────────┐
                 │  topic "commandes-creees"  (3 partitions)             │
                 └───────┬───────────────────────────────┬───────────────┘
                         │ group "clients-group"         │ group "statistiques-group"
                         ▼                               ▼
                ┌────────────────┐              ┌──────────────────┐
                │ clients :8083  │              │ statistiques:8084│
                └────────────────┘              └──────────────────┘
```
Aucun appel REST direct entre les services : ils ne se connaissent pas, seul le **contrat de l'événement** est partagé.

## 1.3 / 1.4 Producteur « commandes »
- **Dépendance** : `org.springframework.kafka:spring-kafka` (JSON : Jackson, déjà fourni par `spring-boot-starter-web`).
- **Connexion** : `spring.kafka.bootstrap-servers=localhost:9092`.
- **Topic** : `commandes-creees` (créé par un bean `NewTopic`, 3 partitions).
- **Message** (`CommandeCreee`) :
  `{"commande_id":10,"client_id":2,"produit":"PC","montant":1200,"date_commande":"2026-10-23"}`
  (`date_commande` ajouté pour la question 1.7).
- **Envoi** : `kafkaTemplate.send(topic, cle = client_id, commande)` dans `POST /commandes`.
- **Test** :
```
curl -X POST localhost:8082/commandes -H 'Content-Type: application/json' \
     -d '{"client_id":2,"produit":"PC","montant":1200}'
```

## 1.5 Consommateur « clients »
`@KafkaListener(topics="commandes-creees")` : à chaque message, affiche client (nom), produit, montant et le
**total de commandes par client** (`ConcurrentHashMap<Long, AtomicInteger>`), aussi visible via `GET :8083/clients/stats`.
Observation : les logs du producteur (`partition=… offset=…`) et du consommateur montrent le même couple partition/offset.
Les messages d'un même client arrivent toujours de la même partition (clé = client_id).

## 1.6 Arrêt du service clients
- Les événements produits pendant l'arrêt **ne sont pas perdus** : Kafka les conserve (rétention 7 jours par défaut),
  indépendamment des consommateurs.
- Au redémarrage, `clients` reprend **à l'offset enregistré** pour son groupe (`clients-group`) et reçoit alors tous les
  messages manqués, dans l'ordre (par partition).
- Contraste avec REST : un appel HTTP vers un service arrêté échoue ; ici l'émetteur n'est même pas au courant.
- ⚠️ Les compteurs sont en mémoire : après redémarrage ils repartent de zéro **mais** seuls les messages non encore
  commités sont rejoués → les totaux seront incomplets. En production : base de données ou Kafka Streams.
  Pour rejouer tout l'historique : changer de `group-id` (avec `auto-offset-reset: earliest`).

## 1.7 Deuxième consommateur « statistiques » (8084)
Mêmes messages, groupe `statistiques-group` : commandes par produit (`GET :8084/stats/produits`) et chiffre
d'affaires par mois (`GET :8084/stats/ca`, clé `YYYY-MM` calculée depuis `date_commande`).
Pour tester un autre mois : `-d '{"client_id":1,"produit":"PC","montant":900,"date_commande":"2026-09-15"}'`.

## 1.8 Groupes de consommateurs
Le `group-id` et le port se règlent par variables d'environnement :
```
# a) Deux consommateurs dans le MÊME groupe
GROUP_ID=groupe-A SERVER_PORT=8083 mvn spring-boot:run     # terminal 1 (dans clients)
GROUP_ID=groupe-A SERVER_PORT=8085 mvn spring-boot:run     # terminal 2
# b) Deux consommateurs dans des groupes DIFFÉRENTS
#    lancer clients (clients-group) et statistiques (statistiques-group)
```
Observation : avec le **même** groupe, les partitions sont **réparties** entre les deux instances (chaque message n'est
traité que par **une** instance → répartition de charge / scalabilité). Avec des groupes **différents**, chaque groupe
reçoit **tous** les messages (publication/abonnement : chaque service fait son propre traitement).
Limite : dans un groupe, il ne peut y avoir plus de consommateurs actifs que de partitions (3 ici) ; les autres restent inactifs.
Vérifier dans Kafka UI : *Consumers* → groupes, partitions assignées, *lag*.
Astuce : poster plusieurs commandes avec des `client_id` variés pour que les 3 partitions soient utilisées.

## 1.9 Philosophes avec Kafka
Je n'ai pas vu votre version précédente des philosophes : j'ai donc écrit une version autonome.
**Centralisée** (`philosophes-centralise/`, code fourni) : un **arbitre** unique + N philosophes.
- Topic `philo-demandes` (1 partition) : `i:DEMANDE` / `i:LIBERATION` ; topic `philo-autorisations` : `i`.
- Une seule partition ⇒ Kafka fournit un **ordre total** des demandes ; l'arbitre accorde les deux fourchettes
  **atomiquement** (tout ou rien) ⇒ pas d'interblocage ; file FIFO ⇒ pas de famine.
- Les philosophes n'ont pas d'état partagé : ils échangent des messages, le timeout évite qu'un philosophe se bloque.
- Lancement : `docker compose up -d` puis `mvn spring-boot:run` dans `philosophes-centralise`.

**Distribuée** (conception, non codée) : plus d'arbitre.
- Chaque philosophe `i` est un service (`group-id = philo-i`) ; un topic `fourchettes` à N partitions, la **partition k =
  fourchette k** (clé = k). Le philosophe qui en a besoin y publie `REQUEST(k, i)`, le propriétaire courant la lui
  renvoie `TRANSFER(k, i)` s'il ne mange pas (algorithme de **Chandy-Misra**, fourchettes « propres/sales »).
- Variante simple : numéroter les fourchettes et acquérir **toujours la plus petite d'abord** (ordre global) ⇒ pas de cycle.
- Panne d'un philosophe : bail (timeout) sur la fourchette + Circuit Breaker, comme dans la partie résilience.
- Kafka garantit que les messages d'un philosophe ne sont pas perdus s'il redémarre, mais les doublons sont possibles
  (livraison « au moins une fois ») ⇒ messages **idempotents**.
