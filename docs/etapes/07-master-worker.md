# Étape 7 — Master–Worker sur un graphe (§5)

## Architecture
Un seul service `graph-compute`, rôle `ROLE=MASTER|WORKER`. Les workers envoient un **heartbeat** (1 s) ; le master les déclare morts après 3 s de silence.

```mermaid
sequenceDiagram
  participant C as client
  participant M as master
  participant W1 as worker
  participant W2 as worker
  C->>M: POST /api/jobs/degrees
  M->>M: génère le graphe (graine), partitionne par v mod P
  M->>W1: Task{jobId, taskId, attempt, CSR partition}
  M->>W2: Task
  W1-->>M: TaskResult (out-degrees exacts + in-degrees partiels)
  W2-->>M: TaskResult
  M->>M: somme des in-degrees, premier résultat par taskId
```

## Partitionnement (choisi) : par sommet source, par hachage
Propriétaire(v) = `v mod P`. **Données envoyées à un worker** : ses sommets et leur liste d'adjacence sortante complète (CSR : `vertices`, `offsets`, `targets`). Comparaison :
| | par sommets (hachage) | par sommets (plages) | par arêtes |
|---|---|---|---|
| Données | listes complètes de mes sommets | idem | un paquet d'arêtes |
| Degré sortant | exact localement | idem | partiel, à sommer |
| Équilibre | bon (hubs dispersés) | mauvais en BA (hubs aux petits indices) | parfait en nombre d'arêtes |
| Double comptage | impossible | impossible | impossible si chaque arête a 1 seul paquet |
Retenu : hachage, car le degré sortant est exact et l'équilibre est bon; le degré entrant utilise des comptes partiels additionnés.

## Absence de double comptage
Chaque arête (u→v) est dans la liste de **u uniquement**, donc dans une seule partition, même quand v appartient à un autre worker. Le master vérifie qu'un sommet n'est reçu qu'une fois (sinon exception). Preuve par test : `DegreesCorrectnessTest` compare au calcul séquentiel pour 1, 2, 3, 7, 16 partitions sur ER et BA, et `sum(in) == |E|`.

## Pannes
- **Timeout par tâche**, **relance sur un autre worker** (≤ 4 tentatives) ;
- **Exécution spéculative** : tâche sans résultat après `SPECULATIVE_AFTER_MS` ⇒ copie sur un autre worker, premier résultat gagnant (comme les tâches de secours MapReduce) ;
- **Idempotence** : `CompletableFuture.complete` : le premier résultat d'un `taskId` gagne, les doublons tardifs sont comptés (`lateDuplicates`) puis ignorés.
Tests `FaultToleranceTest` : worker tué (relances), worker lent (spéculation + doublon ignoré), tous morts (échec propre). Docker : un worker tué pendant un job ⇒ `speculative: 4`, résultat identique (sumInDegree = |E|).

## Accessibilité s → t : BFS parallèle par niveaux (BSP)
Master : frontière + ensemble des visités. Super-étape : répartition de la frontière par propriétaire, EXPAND par les workers (voisins), fusion au master, barrière. Arrêt si t atteint ou frontière vide. Super-étapes = distance. Test par propriétés (jqwik, 200 graphes aléatoires) contre un BFS séquentiel. Limites : workers sans état (adjacence envoyée avec la tâche), barrière à chaque niveau; BFS bidirectionnel non fait.

## Kafka (étape 8)
`TaskTransport` est l'interface qui permettra de remplacer HTTP par des topics `graph-tasks` / `graph-results`.
