# Étape 4 — Protocole distribué par jetons (le cœur du projet)

## 1. Contraintes du sujet
Chaque philosophe est un microservice Spring Boot ; messages HTTP ; **aucun superviseur central** ; chaque Pi gère initialement Fi et son **jeton unique** ; pas de service dédié aux fourchettes ; un philosophe peut demander **deux fourchettes quelconques** ; correct sous demandes concurrentes.

## 2. Idée générale
La fourchette Fk est représentée par **un seul jeton Tk** : le droit exclusif de l'utiliser. Manger = détenir les deux jetons de sa paire. Les jetons voyagent entre philosophes. Comme personne ne sait où est un jeton, le demandeur **diffuse** sa demande à tous.

## 3. Modèle et hypothèses
- Messages HTTP : peuvent être **perdus, dupliqués, retardés, reçus dans le désordre**.
- Nœuds : lents ou temporairement indisponibles tolérés ; **crash définitif d'un détenteur de jeton : hors périmètre** (limite assumée).
- Pas d'horloge globale : Lamport pour les priorités.

## 4. Les messages (`sealed interface Message`)
- `REQUEST {msgId, from, ts, seq, forks[a,b], needed, lamport, vector}` : diffusé ; « je veux {a,b}, j'attends maintenant `needed` » ;
- `TOKEN {msgId, from, fork, version, lastServed, …}` : un seul destinataire ; **la réponse HTTP 2xx est l'accusé de réception** ;
- `RELEASE {msgId, from, ts, …}` : diffusé à la fin du repas, permet d'oublier les demandes servies.
`msgId` est **déterministe** (dérivé du contenu : `T3-v55`) : une retransmission a le même identifiant, donc se reconnaît.

## 5. La règle d'attribution des deux fourchettes (`AttributionStrategy`)
Quelles deux fourchettes demander ? Trois stratégies : `ring` ({i, i+1}), `random`, **`least-contended`** (défaut : les deux fourchettes ayant le moins de demandes mémorisées, égalités tirées au hasard). Choix par défaut : elle répartit la charge. C'est une **heuristique locale** : la correction du protocole n'en dépend pas. La paire choisie est incluse dans la demande.

## 6. L'algorithme en mots
1. **Faim** : `ts ← max(local, externe) + 1` ; trier la paire (a<b) ; mémoriser ; diffuser REQUEST(needed=a) ; tenter de se servir.
2. **`dispatch(k)`** (cœur) : si je détiens Tk et qu'il n'est pas verrouillé, je regarde les demandes mémorisées non servies et je choisis la plus prioritaire (plus petit `(ts, id)`). Si c'est moi : je **verrouille** le jeton (je ne le cède plus) ; sinon je le **cède** à ce demandeur.
3. Après avoir verrouillé Ta, je demande Tb (diffusion needed=b). Quand j'ai Tb : je mange.
4. **Fin de repas** : déverrouiller, diffuser RELEASE, puis donner chaque jeton au demandeur suivant le plus prioritaire.
5. **Réception d'un jeton** : si `version ≤` plus grande version vue ⇒ doublon/périmé, ignoré ; sinon je le prends et `dispatch`.
6. **Minuterie** : rediffuser la même demande et renvoyer les jetons non acquittés (même version).

## 7. Transfert fiable d'un jeton
Cession : l'émetteur **retire le jeton de son état avant l'envoi**, incrémente la version et le garde `en transit` jusqu'au 2xx. C'est l'invariant clé de sûreté : à aucun moment deux nœuds ne se croient détenteurs.
- ACK perdu ⇒ l'émetteur renvoie la même version ; le récepteur reconnaît le doublon (version ≤ vue), l'ignore et répond 2xx ⇒ transit effacé.
- **Livraison au moins une fois + déduplication = traitement effectivement unique.**
- **Récepteur mort avec le jeton** : le jeton est perdu. On perd la **vivacité** (demandeurs bloqués, détectable par timeout) mais pas la **sûreté**. Régénérer un jeton exige un **consensus** : si on le régénère alors que l'ancien est seulement lent, il y en a deux (violation). Mort et lent sont indiscernables en asynchrone (FLP). C'est le pont vers l'étape 5.

## 8. Arguments de correction
**Invariants** (vérifiés par `NodeState.checkInvariants()` à chaque pas) : I1 un jeton n'est jamais détenu *et* en transit ; I2 un jeton verrouillé est détenu, et qui mange verrouille ses deux jetons ; I3 la version d'un jeton détenu est la plus grande vue.
- **Sûreté (exclusion mutuelle)** : retrait avant envoi + acceptation d'une seule version croissante ⇒ au plus un détenteur par jeton ; manger exige deux jetons verrouillés ; donc deux mangeurs d'une fourchette contrediraient I1.
- **Pas d'interblocage** : on n'attend Tb qu'en détenant Ta avec a<b. Le graphe d'attente va vers des indices strictement croissants : **acyclique** (hiérarchie des ressources de Dijkstra, casse l'attente circulaire). Un détenteur au repos cède toujours.
- **Pas de famine / équité** : service par `(ts, id)` croissant ; un nouvel horodatage est strictement supérieur à tout ce que le nœud a vu, donc ne double pas une demande déjà connue. Hypothèses : repas finis, réseau finalement fiable. C'est une **esquisse rigoureuse**, pas une preuve formelle (TLA+ le ferait).

## 9. Pourquoi pas « wound-wait » ?
Le sujet suggérait de céder un jeton à une demande plus prioritaire pendant qu'on a faim. J'ai choisi **acquisition ordonnée + jeton verrouillé** : preuve plus simple, pas de retour en arrière ni de jetons qui font des allers-retours. Coût : on garde Ta un peu plus longtemps.

## 10. Architecture du code
- **`ProtocolEngine.step(état, entrée) → (nouvel état, effets)`** : fonction **pure** (pas de thread, réseau, horloge système ni aléatoire). Se teste exhaustivement et rejoue des exécutions entières sur un réseau simulé.
- **`ProtocolNode`** : acteur — une `BlockingQueue` d'entrées traitée par **un seul thread**. Pas d'état partagé ⇒ pas de course interne ni d'interblocage ; raisonnement séquentiel conforme aux preuves. Les contrôleurs HTTP ne font qu'enfiler ; les envois partent sur des threads virtuels (jamais de réseau sous verrou, sinon deux nœuds s'appelant mutuellement pourraient s'interbloquer).
- **`HttpTransport`** : Resilience4j `Retry`, backoff exponentiel + **gigue** (évite des retries synchronisés), timeouts de connexion/lecture. Au-delà, la retransmission périodique du nœud reprend.
- `FaultInjector` : `/admin/latency`, `/admin/drop-rate`, `/admin/pause` pour la démo.

## 11. Complexité et comparaisons
Messages par repas ≈ `3(N−1)+2` : 2 diffusions REQUEST, 1 RELEASE, ≤ 2 TOKEN (14 pour N=5 ; mesuré 14,3).
- **Ricart-Agrawala** : diffusion horodatée + N−1 permissions ; nous reprenons horodatage et priorité mais avec des jetons.
- **Suzuki-Kasami** : un jeton unique avec `LN[]` ; nous : un jeton par fourchette, `lastServed` ≈ `LN[]`.
- **Chandy-Misra** : fourchettes entre voisins ; nous : paires quelconques, anti-interblocage par ordre global.

## 12. Tests
`ProtocolEngineTest` (règles une par une) · `SimulatedNetworkTest` (21 exécutions, pertes 20 %, doublons, désordre ; invariants après chaque pas) · `ProtocolNodeUnitTest` (Mockito) · `ProtocolNodeClusterTest` (concurrence, pertes, pause, **limite**) · `FiveNodesIT` (5 services HTTP) · Docker : 440 repas, Jain 0,9986, aucune alerte.

## 13. Limites
Jeton perdu si le détenteur meurt ; état en mémoire (un redémarrage perd les jetons) ; ACK = « reçu » et non « traité » ; diffusion O(N).
