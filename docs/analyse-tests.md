# Analyse de la stratégie de tests (§4)

## Pyramide
| Niveau | Où | Outils | Tag |
|---|---|---|---|
| Unitaire | chaque module (`ProtocolEngineTest`, `LamportClockTest`, `ForkTableContractTest`…) | JUnit 5, Mockito, AssertJ | — |
| Intégration | `FiveNodesIT`, `DeadlockIT`, `PairVariantsIT`, `ZkForkAccessIT` | SpringApplicationBuilder (ports aléatoires), curator-test | `integration` |
| Concurrence | `PairCourseConcurrencyTest`, `ProtocolNodeClusterTest`, `ZkForkAccessIT` | porte de départ (`CountDownLatch`), `@RepeatedTest` | `concurrence` |
| Résilience | `TransportWireMockTest`, `ToxiproxyClusterTest` | WireMock, Toxiproxy (Testcontainers), Awaitility | `resilience` |
| Réseau simulé | `SimulatedNetworkTest` | moteur pur + pertes/doublons/désordre à graine | — |
| Analyse de trace | `etape-06-tests/TraceAnalyzer` | lit `trace.json` | — |

`./mvnw test` = unitaires seuls ; `./mvnw verify -Pintegration` = tout (+ rapport JaCoCo).

## Propriété → type → test → confiance
| Propriété | Type | Vérifiée par | Confiance |
|---|---|---|---|
| Exclusion mutuelle par fourchette (jetons) | sûreté | `ProtocolEngineTest`, `SimulatedNetworkTest` (invariants à chaque pas), `FiveNodesIT`, `ToxiproxyClusterTest`, `TraceAnalyzer` | élevée (milliers d'entrelacements aléatoires), non prouvée |
| Exclusion mutuelle (verrou, ZK) | sûreté | `PairCourseConcurrencyTest`, `ZkForkAccessIT` | élevée |
| Un seul détenteur de jeton | sûreté | `NodeState.checkInvariants()` après chaque pas | élevée |
| Absence d'interblocage (jetons) | vivacité | tous les cas finissent leurs repas (`SimulatedNetworkTest`, 60 exécutions) | moyenne : empirique |
| Absence de famine / équité | vivacité | Jain ≥ 0,85 ; 40 repas chacun en simulation | moyenne |
| Reprise après perte de messages | vivacité | `SimulatedNetworkTest` (20 % pertes), `ProtocolNodeClusterTest`, `TransportWireMockTest` | moyenne à élevée |
| Reprise après coupure / latence | vivacité | `ToxiproxyClusterTest` | moyenne |
| Libération après panne d'un philosophe (ZK) | vivacité | `ZkForkAccessIT.laSessionExpiree…` | élevée (mécanisme ZooKeeper) |
| Non-reprise : détenteur de jeton mort | **non garantie** | `ProtocolNodeClusterTest.limite…` (montre la limite) | — |

## Ce que les tests ne peuvent pas prouver
- « Les tests montrent la présence de bogues, pas leur absence » (Dijkstra) : une suite verte n'est pas une preuve.
- **Explosion des entrelacements** : N nœuds × messages × pertes ⇒ un espace d'états exponentiel ; la simulation en échantillonne une infime partie.
- **Non-déterminisme** : threads, JIT, réseau ; une course peut ne se manifester qu'une fois sur un million (voir `FailleHashMapTest`, ignoré quand non observée).
- **Vivacité** : « finit par manger » n'est pas réfutable par un test fini (on ne voit qu'un horizon).
- Les horloges physiques de la trace sont celles d'une même machine : la sûreté est évaluée sur des chevauchements *observables*.

## Ce qui exigerait une vérification formelle
Model checking (TLA+/TLC) du protocole de l'étape 4 : espace d'états complet pour 3 philosophes, invariants de sûreté (`TypeOK`, un détenteur par jeton, exclusion mutuelle) et propriété de vivacité (`<>eating` sous équité faible). Spécification esquissée dans `docs/formel/` (non exécutée dans cet environnement : voir PROGRESS).

## Résultats chiffrés
Voir `docs/resultats-tests.md`.
