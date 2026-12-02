# Couverture du sujet (projet.pdf)

Statut : ✅ fait et vérifié · 🟡 fait, non exécuté dans l'environnement · ❌ non fait

| § | Exigence | Où | Statut |
|---|---|---|---|
| 1 | N instances indépendantes de philosopher-service | `etape-01…/philosopher-service`, compose | ✅ |
| 1 | Durées aléatoires, aucune ressource partagée, repas simultanés | `Philosopher`, `NoForks` | ✅ |
| 1 | Moniteur : HUNGRY/EATING/DONE, horloge logique locale, historique, tableau de bord | `commun/monitor-service`, `EventEmitter`, `LamportClock` | ✅ |
| 2 | Philosophe interroge le superviseur, demande, puis la 2e | `NaiveSupervisorForkAccess` | ✅ |
| 2 | Superviseur sans contrôle global (attribuer, libérer) | `NaiveForkTable`, `ForkController` | ✅ |
| 2 | Implémentation naïve + failles par jeu de tests | `Faille*Test`, `DeadlockIT`, `docs/failles-etape-2.md` | ✅ |
| 3.1 | Deux fourchettes en même temps, sans verrou, course | `UnsafeForkTable`, `PairCourseConcurrencyTest` | ✅ |
| 3.2 | Section critique avec verrou (vérifier F_i, F_i+1, réserver ou refuser) | `LockedForkTable`, `FairForkTable` | ✅ |
| 3.3 | Microservices philosophes, messages HTTP, aucun superviseur | `etape-04…`, `ProtocolController` | ✅ |
| 3.3 | Jeton unique par fourchette qui circule | `ProtocolEngine`, `NodeState` | ✅ |
| 3.3 | Diffusion de demandes horodatées, mémorisation | `Effect.BroadcastRequest`, `pending` | ✅ |
| 3.3 | Protocole conçu, règle d'attribution des deux fourchettes | `docs/protocole.md`, `AttributionStrategy` | ✅ |
| 3.3 | Demandes simultanées, délais et retransmissions | acteur, `Timeout`, Resilience4j | ✅ |
| 3.3 | Une fourchette jamais utilisée par deux philosophes | `NodeState.checkInvariants`, `SimulatedNetworkTest`, `FiveNodesIT` | ✅ |
| 3.3 | Équité, interblocage, famine : étude et mécanismes | `docs/protocole.md` §7, Jain | ✅ (esquisse, pas preuve formelle) |
| 3.3 | Tests multi-philosophes + analyse de traces | `FiveNodesIT`, `TraceAnalyzer` | ✅ |
| 3.4 | Solution ZooKeeper + comparaison | `etape-05…`, `docs/comparaison-zookeeper.md` | ✅ (compose 🟡) |
| 4 | Tests unitaires JUnit 5 + Mockito | tous modules, `ProtocolNodeUnitTest` | ✅ |
| 4 | Tests d'intégration multi-services | `FiveNodesIT`, `ZkForkAccessIT` | ✅ |
| 4 | Tests de concurrence | `PairCourseConcurrencyTest`, `ProtocolNodeClusterTest` | ✅ |
| 4 | Tests de résilience (latence, timeouts, coupures) | `TransportWireMockTest`, `ToxiproxyClusterTest` | ✅ |
| 4 | Analyse des traces | `TraceAnalyzer` | ✅ |
| 5 | Master-Worker, générateurs, degrés, partitionnement, double comptage | `etape-07…` | ✅ |
| 5 | Pannes : heartbeat, timeout, relance, idempotence, spéculation | `JobService`, `FaultToleranceTest` | ✅ |
| 5 | Performances (Amdahl, graphiques) | `bench/`, `docs/performances.md` | ✅ |
| 5 | Accessibilité s→t, BFS parallèle par niveaux | `JobService.reach`, `ReachCorrectnessTest` | ✅ (bidirectionnel ❌) |
| 6 | Docker multi-stage, compose | `Dockerfile`, `docker-compose.yml` | ✅ images / 🟡 compose |
| 6 | Kafka (événements, tâches) | `KafkaEventPublisher`, `KafkaTaskTransport` | ✅ (docker run) |
| 6 | Kubernetes (Kustomize, StatefulSet) | `etape-08-devops/k8s` | 🟡 |
| 6 | CI/CD GitHub Actions | `.github/workflows` | 🟡 |
| 6 | Supervision (Prometheus, Grafana provisionné), logs JSON + MDC | `MetricsEventPublisher`, `observabilite/` | ✅ métriques/logs, 🟡 Grafana |
| 6 | Traçage distribué (bonus) | — | ❌ |
| 7 | README, rapport, oral, questions, fiches | `README.md`, `docs/` | ✅ |
| 4 (bonus) | TLA+ du protocole | `docs/formel/Jetons.tla` | 🟡 esquisse non exécutée |
