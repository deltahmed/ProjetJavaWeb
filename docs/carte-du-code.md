# Carte du code

## Parcours de lecture recommandé
1. `commun-core` : `LamportClock` → `VectorClock` → `PhilosopherEvent`/`EventType` → `EventEmitter` → `Philosopher` → `ForkAccess` → `InvariantChecker`.
2. `monitor-service` : `EventStore` → `ViewBuilder` → `DeadlockDetector` → `MonitorController`.
3. Étape 2 : `NaiveForkTable` → `Faille*Test`.
4. Étape 3 : `ForkTable` → `UnsafeForkTable` → `LockedForkTable` → `FairForkTable` → `PairCourseConcurrencyTest`.
5. Étape 4 : `Message` → `NodeState` → `ProtocolEngine` → `ProtocolNode` → `HttpTransport` → `SimulatedNetworkTest`.
6. Étape 5 : `ZkForkAccess` → `ZkForkAccessIT`.
7. Étape 7 : `Partitioner` → `WorkerComputation` → `JobService.runReliably` → `FaultToleranceTest`.
8. Étape 8 : `MetricsEventPublisher`, `KafkaEventPublisher`, `KafkaWorkerListener`.

## Classes importantes
| Classe | Rôle | Collaborateurs | Invariant | À dire à l'oral |
|---|---|---|---|---|
| `LamportClock` | horloge logique thread-safe | `EventEmitter`, `ProtocolNode` | monotone | a → b ⇒ L(a)<L(b), pas la réciproque |
| `EventEmitter` | estampille et publie | `EventPublisher` | une horloge par philosophe | partage Lamport entre la boucle et l'accès aux fourchettes |
| `Philosopher` | boucle pense/faim/mange | `ForkAccess`, `Sleeper` | EATING après acquisition, DONE avant libération | tout le non-déterminisme est injecté |
| `HttpEventPublisher` | envoi asynchrone non bloquant | monitor | file bornée, perte comptée | un moniteur lent ne bloque jamais un philosophe |
| `InvariantChecker` | sûreté et équité sur une trace | monitor, tests | — | oracle commun des tests |
| `NaiveForkTable` | superviseur volontairement faux | `ForkController` | aucun | 7 failles, chacune testée |
| `LockedForkTable` | section critique | `ReentrantLock` | paire détenue en entier ou pas du tout | ne vaut que dans une JVM |
| `FairForkTable` | FIFO + verrou équitable | horloge injectée | un attendant ne peut être doublé | oublie les attendants disparus |
| `ProtocolEngine` | cœur pur du protocole | `NodeState`, `Input`, `Effect` | I1, I2, I3 (`checkInvariants`) | même entrée ⇒ même sortie |
| `ProtocolNode` | acteur mono-thread | `Transport`, `EventEmitter` | un seul thread touche l'état | jamais de réseau dans le moteur |
| `HttpTransport` | envoi HTTP + Resilience4j | RestClient | n'attend jamais le moteur | backoff exponentiel + gigue |
| `AttributionStrategy` | choix de la paire | `ProtocolNode` | deux fourchettes distinctes | la correction n'en dépend pas |
| `ZkForkAccess` | verrous Curator | `InterProcessMutex` | ordre croissant | fencing token, listener de connexion |
| `JobService` | master : tâches fiables | `WorkerRegistry`, `TaskTransport` | un résultat par taskId | relance, spéculation, idempotence |
| `Partitioner` | découpage CSR par hachage | `Graph` | une arête = une partition | pas de double comptage |
| `MetricsEventPublisher` | événements → métriques | Micrometer | — | décorateur, protocole inchangé |
