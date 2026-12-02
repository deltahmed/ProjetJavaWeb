# Tests de concurrence et de résilience

## Définition
Rendre reproductibles des défauts d'entrelacement et de réseau.

## Intuition
Porte de départ (CountDownLatch), barrières, répétitions, injection de pannes, invariants vérifiés sur la trace.

## Dans notre projet
`PairCourseConcurrencyTest`, `ProtocolNodeClusterTest`, `SimulatedNetworkTest`, `TransportWireMockTest`, `ToxiproxyClusterTest`, `TraceAnalyzer`.

## Fonctionnement interne (grandes lignes)
Awaitility pour la vivacité ; graine fixée ; tags JUnit integration/concurrence/resilience.

## Alternatives
Model checking (TLC), property-based testing (jqwik).

## Limites
Un test ne prouve pas l'absence de bogue ; explosion des entrelacements.

## Auto-évaluation
1. Pourquoi une porte de départ ?
2. Que prouve (ou non) un test de vivacité ?
3. Pourquoi simuler le réseau ?
