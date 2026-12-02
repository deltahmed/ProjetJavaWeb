# Protocole distribué par jetons (§3.3)

Document de conception. L'implémentation : `etape-04-protocole-jetons/philosopher-service` — `protocol/ProtocolEngine` (fonction pure), `node/ProtocolNode` (acteur), `node/HttpTransport` (HTTP + Resilience4j).

## 1. Modèle et hypothèses
- N philosophes `P0..P(N-1)`, un microservice Spring Boot chacun, **aucun superviseur**, messages HTTP. Pas de service dédié aux fourchettes.
- La fourchette `Fk` = un **jeton unique** `Tk`. Au départ `Pk` détient `Tk` (version 0). Manger = détenir les deux jetons de sa paire.
- **Réseau** : messages perdus, dupliqués, retardés, livrés dans le désordre (HTTP + retransmissions). **Nœuds** : lenteurs et indisponibilités temporaires tolérées ; **crash définitif d'un détenteur de jeton : hors périmètre** (§9).
- **Pas d'horloge globale** : horloges de Lamport (priorité) et vectorielles (analyse de traces).

## 2. Règle d'attribution des deux fourchettes
La paire `{x,y}` est choisie par une `AttributionStrategy` et **incluse dans la demande**.
| Stratégie | Règle |
|---|---|
| `ring` | `{i, (i+1) mod N}` (le dîner classique) |
| `random` | deux fourchettes quelconques au hasard |
| `least-contended` (**défaut**) | les deux fourchettes ayant le moins de demandes mémorisées localement, égalités tirées au hasard |

Défaut = `least-contended` : elle répartit la charge (on évite les jetons déjà convoités), ce qui réduit les attentes. C'est une heuristique : chaque nœud ne voit que les demandes déjà reçues. **La correction ne dépend pas de la stratégie.**
**Ordre d'acquisition** : toujours le plus petit indice d'abord (`a = min`, `b = max`).

## 3. Messages (`sealed interface Message`)
| Message | Contenu | Envoi | Idempotence |
|---|---|---|---|
| `REQUEST` | `msgId, from, ts, seq, forks[a,b], needed, lamport, vector` | diffusé à tous (`POST /protocol/request`) | `msgId = R{from}-{seq}-{needed}`, rejouable |
| `TOKEN` | `msgId, from, fork, version, lastServed, lamport, vector` | à un seul (`POST /protocol/token`) | `msgId = T{fork}-v{version}` ; version ≤ vue ⇒ ignoré |
| `RELEASE` | `msgId, from, ts, lamport, vector` | diffusé (`POST /protocol/release`) | `L{from}-{seq}` |
| `ACK` | réponse HTTP **2xx** au `TOKEN` (pas de corps) | — | un ACK perdu ⇒ retransmission, doublon ignoré |
| `RETRANSMIT` | rediffusion du même `REQUEST` / renvoi du même `TOKEN` (entrée `Timeout`) | périodique | mêmes `msgId`, `ts`, `seq`, `version` |

Les `msgId` sont **déterministes** (dérivés du contenu) : une retransmission est reconnaissable. Le jeton porte `lastServed[r]` (dernier `ts` de `r` servi pour cette fourchette, comme `LN[]` de Suzuki-Kasami) pour éliminer les demandes périmées.

## 4. Pseudo-code (état : `held, versions, served, inTransit, locked, pending, phase, ts, seq, a, b, stage`)
```
Hunger(x,y):   a←min, b←max ; lamport←max(lamport,ext)+1 ; ts←lamport ; seq++ ; phase←WAITING ; stage←1
               pending[a][me]←ts ; diffuser REQUEST(needed=a) ; dispatch(a)
Request(r,ts,k):  lamport←max+1 ; si ts ≤ served[k][r] : ignorer (périmée) sinon pending[k][r]←max(…,ts) ; dispatch(k)
Token(k,v,LS):    lamport←max+1 ; si v ≤ versions[k] : ignorer (doublon/périmé)
                  sinon versions[k]←v ; held[k]←(v,LS) ; served[k]←LS ; inTransit[k]←∅ ; dispatch(k)
Release(r,ts):    pour chaque k : oublier pending[k][r] si ≤ ts
Finished:         phase←IDLE ; locked←∅ ; diffuser RELEASE ; dispatch(a) ; dispatch(b)
Ack(k,v):         si inTransit[k].version = v : inTransit[k]←∅
Timeout:          si WAITING : rediffuser REQUEST(needed = stage==1 ? a : b) ; renvoyer chaque inTransit

dispatch(k):   si k∉held ou k∈locked : fin
               w ← min (ts,id) des pending[k] non servies ; si aucun : fin (jeton au repos)
               si w = me : served[k][me]←ts ; locked∪←k
                     si k=a et stage=1 : stage←2 ; pending[b][me]←ts ; diffuser REQUEST(needed=b) ; dispatch(b)
                     si k=b et stage=2 : phase←EATING
               sinon : retirer k de held (AVANT l'envoi) ; version←version+1 ; inTransit[k]←(w,version) ; envoyer TOKEN
```
**Choix de conception** : la suggestion « wound-wait » (céder un jeton à une demande plus prioritaire pendant qu'on a faim) est remplacée par l'**acquisition ordonnée + jeton verrouillé** : un nœud qui détient `Ta` pour sa demande ne le cède jamais, car l'ordre croissant garantit déjà l'absence d'interblocage. Plus simple à prouver (pas de retour en arrière), au prix d'un `Ta` gardé un peu plus longtemps (voir `docs/decisions.md` D6).

## 5. Diagramme d'états d'un philosophe
```mermaid
stateDiagram-v2
  [*] --> IDLE
  IDLE --> WAITING1: Hunger (diffuse REQUEST a)
  WAITING1 --> WAITING2: jeton Ta obtenu et verrouillé (diffuse REQUEST b)
  WAITING2 --> EATING: jeton Tb obtenu
  EATING --> IDLE: Finished (diffuse RELEASE, cède les jetons)
  WAITING1 --> WAITING1: Timeout (rediffuse même REQUEST)
  WAITING2 --> WAITING2: Timeout
```

## 6. Diagrammes de séquence
**Cas simple** (P1 veut {1,2}, P2 est au repos) :
```mermaid
sequenceDiagram
  participant P1
  participant P2
  Note over P1: détient T1, verrouille T1
  P1->>P2: REQUEST(ts=5, needed=2)
  P2->>P1: TOKEN(fork 2, v1)
  P1-->>P2: 200 (ACK)
  Note over P1: mange {1,2}
  P1->>P2: RELEASE(ts=5)
```
**Deux demandes concurrentes pour F0** (P3 ts=5, P2 ts=5, ex æquo) : P0 mange ; à la fin il retient `(5,P2) < (5,P3)` et envoie TOKEN à P2 ; P3 attend (jamais doublé car l'ordre `(ts,id)` est total).
```mermaid
sequenceDiagram
  participant P3
  participant P0
  participant P2
  P3->>P0: REQUEST(ts5,F0)
  P2->>P0: REQUEST(ts5,F0)
  Note over P0: mange, jeton verrouillé : cession différée
  P0->>P2: TOKEN(F0,v1) après le repas
  P2->>P0: (plus tard) TOKEN(F0,v2) vers P3 selon lastServed
```
**Cession de jeton** : l'émetteur retire le jeton de son état, incrémente la version, le garde en `inTransit` jusqu'au 2xx.
**Retransmission après perte** :
```mermaid
sequenceDiagram
  participant A
  participant B
  A->>B: TOKEN(F2,v3)
  B--xA: 200 perdu (ACK)
  Note over A: Timeout : jeton toujours inTransit
  A->>B: TOKEN(F2,v3) (même msgId)
  Note over B: version 3 ≤ vue : ignoré
  B-->>A: 200 → inTransit effacé
```
**Philosophe lent** : un nœud avec latence répond tard ; les envois sont asynchrones (threads virtuels) et le moteur ne bloque jamais ; les demandeurs retransmettent. Le système reste correct, seulement plus lent.

## 7. Arguments de correction
**Invariants nommés** (vérifiés par `NodeState.checkInvariants()` et par le réseau simulé après chaque pas) :
- **I1 (un détenteur)** : un jeton n'est jamais à la fois détenu et en transit sur un même nœud ; globalement, au plus un nœud le détient.
- **I2 (verrou)** : tout jeton verrouillé est détenu ; qui mange verrouille ses deux jetons.
- **I3 (versions)** : la version d'un jeton détenu est la plus grande vue ; elle augmente de 1 à chaque transfert.

**Sûreté (exclusion mutuelle par fourchette).** L'émetteur retire le jeton de son état *avant* l'envoi ; un récepteur n'accepte que `version > versions[k]` ; donc, parmi toutes les copies en vol (retransmissions), au plus une est acceptée (par le destinataire, une seule fois), et une version déjà dépassée est ignorée. Manger exige `locked ⊇ {a,b}` (I2) et un jeton verrouillé n'est jamais cédé. Deux mangeurs d'une même fourchette impliqueraient deux détenteurs du même jeton, ce qui contredit I1.

**Absence d'interblocage.** Un nœud n'attend `Tb` que s'il détient `Ta` avec `a<b`. Une arête « attend un jeton détenu par » ne va donc que vers des indices strictement plus grands : un cycle est impossible (hiérarchie des ressources de Dijkstra). Le nœud qui attend l'indice maximal ne retient rien d'attendu : il finit de manger puis libère. Un détenteur *au repos* cède toujours.

**Absence de famine / équité.** Les demandes sont servies par `(ts,id)` croissant. Un `ts` neuf est strictement supérieur à tout ce que le nœud a vu (règle de Lamport) : il ne double pas une demande déjà connue. Une demande est donc dépassée par au plus N−1 autres par fourchette. Hypothèses : repas de durée finie, réseau finalement fiable (retransmissions). *Esquisse*, non une preuve formelle (voir `docs/analyse-tests.md`).

**Limite honnête** : l'équité est celle de l'ordre *reçu* ; un retard réseau peut laisser passer une demande plus récente avant l'arrivée d'une plus ancienne.

## 8. Complexité en messages par repas
Deux diffusions `REQUEST` (une par jeton) : `2(N−1)` ; une diffusion `RELEASE` : `N−1` ; au plus 2 `TOKEN`. Total ≈ `3(N−1)+2` = **14 pour N=5** (mesuré en Docker : 14,3 messages/repas, retransmissions comprises).
| Algorithme | Messages / entrée en section critique |
|---|---|
| Ricart-Agrawala | `2(N−1)` (par ressource unique) |
| Suzuki-Kasami | `N` (N−1 REQUEST + 1 TOKEN) |
| Chandy-Misra | dépend du voisinage (≈ 2 à 4 avec 2 voisins) |
| **Le nôtre** | `≈ 3(N−1)+2` : plus cher, car deux ressources, aucun annuaire des détenteurs (diffusion) |

## 9. Défaillances et limites assumées
| Panne | Comportement |
|---|---|
| `REQUEST` perdu | rediffusion périodique tant que `WAITING` |
| `TOKEN` ou son ACK perdu | renvoi périodique du même `msgId` ; doublon ignoré |
| Nœud lent / injoignable un moment | jeton en transit, personne d'autre ne l'utilise ; Resilience4j réessaie (backoff exponentiel + gigue) |
| **Crash définitif d'un nœud qui détient un jeton** | **jeton perdu** : perte de vivacité (détectable par timeout d'attente), pas de la sûreté. Une régénération sûre exige un **consensus** (sinon deux copies : double détenteur) — ex. élection + époque. Observé : après `docker stop` d'un détenteur, les repas continuent tant que les paires évitent ses jetons, puis le système se bloque. **Pont vers l'étape 5 (ZooKeeper)** |
| ACK = « reçu », pas « traité » | un crash entre l'ACK et le traitement perd le jeton : même limite |
| Partition réseau | sûreté préservée, vivacité suspendue |

## 10. Algorithmes classiques
| Algorithme | Repris | Différence |
|---|---|---|
| Ricart-Agrawala | diffusion horodatée, priorité `(ts,id)`, Lamport | jetons au lieu de N−1 permissions |
| Suzuki-Kasami | diffusion + jeton + `lastServed` (≈ `LN[]`) | un jeton **par fourchette** ; file reconstruite depuis les demandes mémorisées |
| Chandy-Misra | fourchette qui voyage | pas de voisinage ; anti-interblocage par ordre global |
| Dijkstra (hiérarchie) | **notre garantie anti-interblocage** | combinée à un protocole réparti |
| Drinking philosophers | paire arbitraire | seulement des paires |

## 11. Concurrence interne
Un **acteur** par nœud : une `BlockingQueue` d'entrées traitée par un seul thread, qui appelle la fonction pure. Les contrôleurs HTTP enfilent seulement ; les envois réseau passent par des threads virtuels. Raison : aucun état partagé ⇒ aucune course interne, raisonnement séquentiel conforme aux preuves ; alternative écartée : un verrou autour de tout (risque d'appeler le réseau sous verrou ⇒ interblocage entre deux nœuds).
