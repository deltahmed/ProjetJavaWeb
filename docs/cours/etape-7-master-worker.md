# Étape 7 — Architecture Master–Worker sur un graphe

## 1. Ce que l'étape fait
Un service `graph-compute` avec un rôle `ROLE=MASTER|WORKER`. Le master génère un graphe (Erdős–Rényi, Barabási–Albert, ou fichier d'arêtes), le découpe en tâches, les envoie aux workers en HTTP, agrège. Deux calculs : **degrés** (entrant/sortant) et **accessibilité s→t** (BFS parallèle).

## 2. Générateurs de graphes
- **Erdős–Rényi G(n,m)** : m arêtes tirées au hasard ⇒ degrés autour de la moyenne (binomial), charge naturellement équilibrée.
- **Barabási–Albert** : **attachement préférentiel** (un nouveau sommet se relie à des sommets proportionnellement à leur degré) ⇒ **loi de puissance** : quelques **hubs** de très fort degré (mesuré : degré entrant max ≈ 1253 pour 10⁵ sommets, moyenne 3).
Les deux sont reproductibles par graine ; `GraphSpec` fait voyager la description (pas le graphe).

## 3. Le partitionnement (point central)
**Par sommet (choisi)** : le propriétaire du sommet v est `v mod P` (hachage). Chaque worker reçoit **ses sommets et leur liste d'adjacence sortante complète**, au format **CSR** (3 tableaux : `vertices`, `offsets`, `targets`).
**Par arêtes** : chaque worker reçoit un paquet d'arêtes ; équilibre parfait en arêtes mais les deux degrés sont partiels.
**Hachage plutôt que plages** : en BA les hubs ont de petits indices, des plages contiguës les mettraient tous dans la même partition.

## 4. Absence de double comptage
Chaque arête (u→v) est dans la liste de **u uniquement**, donc dans **une seule partition**, même si v appartient à un autre worker.
- degré **sortant** de u : exact dans sa partition (longueur de sa liste) ;
- degré **entrant** de v : le worker renvoie des **comptes partiels** (par cible) ; le master les **additionne**.
Le master vérifie qu'un sommet n'est reçu qu'une fois (sinon exception). **Preuve par test** : degrés distribués = calcul séquentiel pour 1, 2, 3, 7, 16 partitions sur ER et BA, et somme des degrés entrants = |E|.

## 5. Tolérance aux pannes (comme MapReduce)
- **Heartbeat** : chaque worker s'annonce toutes les secondes ; silence > 3 s ⇒ considéré mort (on ne distingue pas mort/lent en asynchrone).
- **Timeout par tâche**, puis **relance sur un autre worker** (worker en échec évité), ≤ 4 tentatives.
- **Exécution spéculative** : une tâche encore sans résultat après `SPECULATIVE_AFTER_MS` est **aussi** lancée sur un autre worker ; le premier résultat gagne (comme les tâches de secours de MapReduce, contre les *stragglers*).
- **Idempotence** : `CompletableFuture.complete` ⇒ le **premier résultat d'un taskId gagne** ; les doublons tardifs sont comptés (`lateDuplicates`) et ignorés. Indispensable car relance, spéculation et Kafka (au moins une fois) créent des doublons.
Docker : worker tué pendant un job ⇒ `speculative: 4`, résultat identique (somme des degrés entrants = nombre d'arêtes).

## 6. Accessibilité s → t : BFS parallèle par niveaux (modèle BSP)
**BSP** (Bulk Synchronous Parallel) : calcul par **super-étapes** séparées par une **barrière**.
1. Le master garde la frontière et l'ensemble des visités ; il répartit la frontière par propriétaire.
2. Chaque worker renvoie les voisins des sommets reçus.
3. Le master fusionne avec les visités ; **barrière** : on attend tous les workers avant le niveau suivant.
4. Arrêt dès que t est atteint ou que la frontière est vide.
**Nombre de super-étapes = distance(s,t)** (mesuré : 9 niveaux pour une distance de 9). Limites : barrière à chaque niveau (les niveaux étroits sont dominés par la latence) ; workers **sans état** (la frontière voyage avec ses adjacences) ⇒ volume transféré ∝ arêtes de la frontière ; un BFS à partitions résidentes n'enverrait que des identifiants. BFS bidirectionnel : non fait.
Test **par propriétés** (jqwik) : le BFS parallèle donne la même distance que le BFS séquentiel sur 200 graphes aléatoires.

## 7. Performances (benchmark `make bench`)
Mesures : 1, 2, 4, 8 workers × 10⁴, 10⁵, 10⁶ arêtes, 1 échauffement + 3 mesures, médiane. Résultat : séquentiel 4 ms pour 10⁶ arêtes contre 71 ms (1 worker) à 38 ms (4 workers) distribué, puis 48 ms à 8 workers.
**Loi d'Amdahl** : `S(p) = 1 / ((1−f) + f/p)` ; la partie séquentielle (génération, découpage, JSON, agrégation) borne l'accélération. Efficacité `E = S/p`.
Analyse : le calcul est O(E) à constante minuscule ⇒ le coût de **sérialisation et de réseau** (10 à 20 fois le calcul) domine ; 8 workers + master se partagent les mêmes cœurs ; en BA le travail d'agrégation des hubs reste concentré. **Seuil de rentabilité** : quand le calcul par arête dépasse nettement le coût de transfert (calculs itératifs, PageRank) ou que le graphe ne tient pas en mémoire. Pour de simples degrés, un thread séquentiel gagne : résultat honnête, présenté tel quel.

## 8. Variante Kafka (étape 8)
`TaskTransport` abstrait le transport : HTTP (étape 7) ou topics `graph-tasks`/`graph-results` où les workers forment un **groupe de consommateurs** (répartition et **rééquilibrage** par Kafka ; offset validé **après** traitement ⇒ au moins une fois ⇒ idempotence).
