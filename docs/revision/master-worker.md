# Master–Worker et partitionnement

## Définition
Un coordinateur découpe un travail, des workers l'exécutent, le master agrège.

## Intuition
Tolérance aux pannes par timeout, relance, spéculation, idempotence ; équilibre de charge par partitionnement.

## Dans notre projet
`master/JobService`, `WorkerRegistry`, `graph/Partitioner`, `worker/WorkerComputation`, `kafka/*`.

## Fonctionnement interne (grandes lignes)
Heartbeat → registre ; tâche → worker ; premier résultat gagne ; BFS par super-étapes (BSP).

## Alternatives
MapReduce, Spark, Pregel, Kafka Streams.

## Limites
Coût de sérialisation ; déséquilibre dû aux hubs ; master = SPOF.

## Auto-évaluation
1. Comment éviter le double comptage ?
2. Qu'est-ce qu'une tâche spéculative ?
3. Pourquoi la distribution est-elle ici plus lente ?
