# Étape 5 — Verrouillage distribué avec ZooKeeper

## 1. Ce que l'étape fait
Un ensemble ZooKeeper de **3 nœuds** et des philosophes qui utilisent **Apache Curator** : chaque fourchette est un `InterProcessMutex` sur `/diner/forks/k`. Même stratégie d'attribution qu'à l'étape 4 (comparaison honnête), acquisition en **ordre croissant** avec timeout et backoff, option `InterProcessMultiLock`.

## 2. Qu'est-ce que ZooKeeper
Service de coordination **répliqué** qui expose un arbre de **znodes** (petites données) avec :
- des **sessions** (liées à un client, avec timeout) ;
- des znodes **éphémères** (supprimés à la fin de la session) et **séquentiels** (numérotés de façon croissante) ;
- des **watches** (notification de changement).
Il garantit un **ordre total** des mises à jour grâce à **ZAB** (ZooKeeper Atomic Broadcast) : un **leader** ordonne les écritures, validées par une **majorité** (quorum) de nœuds. Avec 2f+1 nœuds on tolère f pannes (3 nœuds → 1 panne).

## 3. La recette du verrou (ce que Curator fait)
1. Chaque tentative crée `/diner/forks/k/_c_<uuid>-lock-0000000N` (éphémère + séquentiel).
2. Elle liste les enfants : si son numéro est le **plus petit**, elle détient le verrou.
3. Sinon elle pose un watch **uniquement sur son prédécesseur immédiat** et attend.
4. À la libération (ou mort de session), le znode disparaît ⇒ le suivant se réveille.
Conséquences :
- **Pas d'effet de troupeau** (herd effect) : une libération réveille un seul client, pas tous ;
- **File FIFO** ⇒ équité ;
- **Libération automatique** si le détenteur tombe : la session expire (ici 6 s), ZooKeeper supprime son znode. C'est la grande différence avec les étapes 2 et 4 (fourchette/jeton perdus).

## 4. Anti-interblocage
Même théorème qu'à l'étape 4 : on acquiert dans l'**ordre croissant** des indices (hiérarchie des ressources). Sans cela, deux philosophes tenant chacun un verrou en attendant l'autre s'interbloqueraient aussi. Si la 2e acquisition échoue (timeout), on **relâche la 1re** avant de réessayer (backoff exponentiel + gigue) pour ne pas bloquer les autres. `InterProcessMultiLock` : tout-ou-rien, mais l'ordre est celui de la liste.

## 5. Le piège : la session expirée pendant le repas
Si le philosophe subit une longue pause (GC, partition) la session peut expirer **alors qu'il croit encore détenir le verrou** : un autre peut le prendre. Deux réponses :
- **Détection** : `ConnectionStateListener` (SUSPENDED / LOST ⇒ événement ERROR, `sessionLost`) ;
- **Fencing token** : numéro croissant attaché à chaque attribution (ici le numéro séquentiel du znode, `lastFencingToken`). Chaque écriture sur la ressource protégée porte le jeton ; la ressource refuse un jeton **plus petit** que le dernier vu ⇒ un ancien détenteur « zombie » est rejeté. Notre ressource (« manger ») n'écrit rien : nous détectons et signalons sans fencing côté ressource (limite assumée).

## 6. Kafka et ZooKeeper
Kafka récent n'utilise plus ZooKeeper : mode **KRaft** (Raft intégré). Raisons : un système de moins à exploiter, métadonnées dans un topic interne répliqué, démarrage et passage à l'échelle plus rapides.

## 7. Observations (Docker)
- 298 repas en ≈ 60 s, Jain 0,9995.
- **Arrêt du leader ZooKeeper** : élection d'un nouveau leader, repas 329 → 429 en 25 s (service continu).
- **Arrêt d'un philosophe** : les autres continuent (459 → 587), ses fourchettes sont libérées par expiration de session.

## 8. Comparaison avec l'étape 4
| Critère | Jetons | ZooKeeper |
|---|---|---|
| Complexité à écrire | élevée (protocole, preuves) | faible (recette) |
| Infrastructure | aucune | ensemble ZK à exploiter |
| Panne d'un philosophe | jeton perdu si détenteur | libération automatique |
| Sûreté | prouvée à la main | déléguée à ZAB + piège de session (fencing) |
| Équité | `(ts, id)` | FIFO des znodes |
| Repas /60 s (une exécution) | 336 | 298 |
| Attente moyenne | 225 ms | 376 ms |
**Quand choisir** : production, détection de panne fiable → ZooKeeper (ou etcd, Raft) ; pas d'infrastructure, but pédagogique → protocole maison.

## 9. Tests
`ZkForkAccessIT` avec un vrai serveur ZooKeeper en mémoire (`curator-test`) : 5 philosophes (ordered et multi) sans violation ; jamais 2 détenteurs (8 clients) ; expiration de session ⇒ libération ; perte de session détectée ; fencing croissant.
