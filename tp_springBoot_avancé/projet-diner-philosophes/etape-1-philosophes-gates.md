# Étape 1 — Philosophes gâtés : horloges logiques et observation

## 1. Ce que l'étape fait
N microservices `philosopher-service` bouclent Penser → A faim → Mange, avec des durées aléatoires. Aucune ressource n'est partagée : tous peuvent manger en même temps. Chaque événement (`HUNGRY`, `EATING`, `DONE`) part vers le `monitor-service` avec une horloge de Lamport locale. Le moniteur reconstruit l'historique et affiche un tableau de bord.

## 2. Pourquoi c'est la base
- Elle fixe **l'outil d'observation** réutilisé jusqu'à l'étape 8 : sans lui, on ne pourrait pas *montrer* un interblocage ou une violation d'exclusion mutuelle.
- Elle introduit le problème central du projet : **dans un système distribué il n'y a pas de temps global**.

## 3. Concept : l'horloge de Lamport
**Problème** : l'heure physique de deux machines diffère (dérive, synchronisation imparfaite). Comment dire « a s'est passé avant b » ?

**Relation « s'est produit avant » (→)** :
1. dans un même processus, a précède b ⇒ a → b ;
2. l'envoi d'un message précède sa réception ;
3. transitivité.
Deux événements sans chaîne de ce type sont **concurrents**.

**Horloge de Lamport** : un entier L par processus.
- événement local ou envoi : `L ← L + 1` (le message porte L) ;
- réception : `L ← max(L, L_reçu) + 1`.

**Propriété** : `a → b ⇒ L(a) < L(b)`. **La réciproque est fausse** : `L(a) < L(b)` ne prouve pas que a a causé b. Deux événements concurrents ont des L quelconques.

Code : `LamportClock` (`AtomicLong`, donc thread-safe : le serveur web et la boucle du philosophe l'utilisent en même temps).

## 4. Concept : ordre total par (lamport, id)
Le moniteur trie par `(lamport, philosopherId)`. L'identifiant départage les égalités pour obtenir un **ordre total** déterministe. À l'étape 1, les philosophes ne s'échangent aucun message : leurs horloges sont **indépendantes**. L'ordre est donc cohérent avec l'ordre local de chaque philosophe mais **n'a aucune valeur causale entre philosophes**. C'est exactement ce qu'on doit pouvoir expliquer à l'oral.

## 5. Concept : horloge vectorielle (préparée ici, utilisée plus tard)
Un compteur par nœud. Comparaison composante par composante : `V(a) < V(b) ⇔ a → b`, et si ni V(a) ≤ V(b) ni V(b) ≤ V(a), les événements sont **concurrents** (ce que Lamport ne sait pas dire). Coût : O(N) par message. Code : `VectorClock`.

## 6. Conception du code
| Élément | Rôle |
|---|---|
| `Philosopher` | boucle ; tout le non-déterminisme est **injecté** (`Clock`, `RandomGenerator` avec graine, `Sleeper`) ⇒ tests instantanés et reproductibles |
| `ForkAccess` | stratégie d'accès aux fourchettes : seule chose qui change d'une étape à l'autre (`NoForks` ici) |
| `EventEmitter` | estampille (Lamport, vecteur, heure) et publie |
| `HttpEventPublisher` | envoi **asynchrone, non bloquant** : file bornée, perte comptée |
| `EventStore` | stockage en mémoire, borné, idempotent (clé philosophe+lamport) |

**Pourquoi un publisher non bloquant ?** Un outil d'observation ne doit jamais ralentir ce qu'il observe. Contrepartie : la trace peut avoir des trous (visibles aux numéros de Lamport manquants).

**Ordre des événements autour du repas** : `EATING` est émis *après* avoir les fourchettes et `DONE` *avant* de les rendre. L'intervalle [EATING, DONE] est inclus dans la possession réelle : si deux intervalles se chevauchent sur une fourchette, c'est une vraie violation (pas de faux positif).

## 7. Ce qu'on observe (`make etape1`)
Plusieurs philosophes « mangent » au même instant, repas équilibrés (indice de Jain ≈ 1), aucune alerte. Cela démontre l'absence de contention, donc l'absence de problème de coordination.

## 8. Questions probables
- Pourquoi L(a) < L(b) n'implique-t-il pas a → b ?
- Pourquoi le moniteur ne peut-il pas dire qui « a mangé en premier » ?
- Pourquoi la publication est-elle asynchrone ?
