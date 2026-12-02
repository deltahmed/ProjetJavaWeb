# TP5 — Résilience des micro-services (Resilience4j)

**Sujet** : `sujet-tp5.pdf`. **Code** : `service-client/` (8081, renvoie un client), `service-commande/` (8080, appelle service-client avec Retry + Circuit Breaker + Timeout + Fallback).

## Lancer
```bash
make tp5                                   # les deux services
curl localhost:8080/commandes/10           # Commande 10 pour le client Alice
docker stop service-client                 # panne
curl localhost:8080/commandes/10           # ~8 s (retry) puis : Service Client indisponible... (fallback)
for i in 1 2 3 4 5 6; do curl -s localhost:8080/commandes/10; echo; done   # le circuit passe OPEN : réponses immédiates
curl localhost:8080/actuator/circuitbreakers                                # "state":"OPEN"
docker start service-client ; sleep 12 ; curl localhost:8080/commandes/10   # HALF_OPEN puis CLOSED
make tp5-lent                              # service-client répond en 10 s : le TimeLimiter coupe à 2 s
make down
```

## Pourquoi
`service-commande` appelle `service-client` en HTTP **synchrone**. Si le client est arrêté, lent ou instable, la panne se **propage** (panne en cascade) : les threads de Tomcat restent bloqués, le service appelant devient lui aussi indisponible. Une **lenteur est plus dangereuse qu'une panne franche**.

## Les mécanismes (annotations Resilience4j, via Spring AOP)
| Mécanisme | Rôle | Réglage (`application.yml`) |
|---|---|---|
| **Fallback** | réponse de repli au lieu de propager l'erreur | `fallbackMethod` (même signature + `Throwable`) |
| **Retry** | rejouer un appel en cas d'échec **transitoire** | `max-attempts: 3`, `wait-duration: 1s` |
| **Circuit Breaker** | couper les appels vers un service qui échoue trop | `sliding-window-size: 5`, `failure-rate-threshold: 50`, `wait-duration-in-open-state: 10s`, `permitted-number-of-calls-in-half-open-state: 2`, `minimum-number-of-calls: 5` |
| **TimeLimiter** | abandonner l'attente d'un service trop lent | `timeout-duration: 2s`, `cancel-running-future: true` |
| **Bulkhead** (cours) | limiter les appels simultanés (cloisonnement) | `max-concurrent-calls` |

**Circuit Breaker, 3 états** : **CLOSED** (normal) → trop d'échecs → **OPEN** (appels rejetés immédiatement, `CallNotPermittedException`, le service distant récupère) → après `wait-duration` → **HALF_OPEN** (quelques appels de test) → succès ⇒ CLOSED, échec ⇒ OPEN.

**Ordre des aspects** (de l'extérieur à l'intérieur) : `Retry( CircuitBreaker( TimeLimiter( appel ) ) )`. Le fallback est donc placé sur `@Retry` : sur `@CircuitBreaker` il transformerait l'erreur en succès *avant* que Retry la voie (une seule tentative). `@TimeLimiter` exige un type asynchrone (`CompletableFuture`). `minimum-number-of-calls` vaut 100 par défaut : on l'aligne sur la fenêtre (5), sinon le circuit ne s'ouvrirait presque jamais. Dépendance `spring-boot-starter-aop` nécessaire (sinon les annotations sont ignorées).

## Réponses
- **§1/§4** Arrêt du client ⇒ chaque appel échoue : `ResourceAccessException ... Connection refused` → erreur 500. `service-commande` est vivant mais ne peut pas répondre : une panne d'un service secondaire ne devrait pas faire tomber le principal.
- **§5 Fallback** : plus d'erreur 500 ; réponse « Service Client indisponible… mode dégradé » (200). La panne est **contenue**.
- **§6 Retry** : 3 tentatives (la 1re comptée), ~2 s d'attente cumulée (en Docker la 1re tentative peut durer plus : résolution DNS d'un conteneur arrêté, ~8 s mesurées). Utile pour les pannes **transitoires**. *Piège* : face à un service totalement HS, 3× plus de requêtes (amplification de la panne) : d'où le Circuit Breaker.
- **§7 Circuit Breaker** : états CLOSED/OPEN/HALF_OPEN ; OPEN quand le taux d'échec de la fenêtre dépasse 50 % ; en OPEN réponse **immédiate** (observé : 5 ms au lieu de secondes) ; HALF_OPEN teste la reprise ; `wait-duration-in-open-state` = durée avant le test.
- **§8 Service lent** : sans protection l'appel dure 10 s ; à plusieurs appels simultanés les threads s'épuisent.
- **§9 Timeout** : après 2 s `TimeoutException`, comptée comme échec (retry/CB/fallback). L'appelant n'attend plus 10 s.
- **§10 Combinaison** : client OK → réponse normale ; arrêté → retry puis fallback ; ≥ 3 échecs sur 5 → OPEN (fallback immédiat) ; 10 s plus tard HALF_OPEN ; client redémarré → CLOSED.

## Lien avec les autres TP
Eureka (TP4) localise le service ; Kafka (TP3) évite l'appel synchrone ; Resilience4j protège quand l'appel synchrone reste nécessaire.
