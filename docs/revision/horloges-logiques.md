# Horloges logiques (Lamport, vectorielles)

## Définition
Compteurs qui ordonnent les événements d'un système distribué sans horloge globale. Lamport : un entier ; vectorielle : un entier par nœud.

## Intuition
Le temps physique n'est pas fiable entre machines. L'ordre « s'est produit avant » (→) est causal : local, ou envoi → réception.

## Dans notre projet
`commun-core/LamportClock` (tick, onReceive, advanceTo), `VectorClock` (onReceive, compare). `EventEmitter` estampille chaque événement ; `ProtocolEngine` gère sa propre valeur Lamport (réception : max+1). Les demandes sont ordonnées par (ts, id). Le moniteur trie par (lamport, id).

## Fonctionnement interne (grandes lignes)
Lamport : événement local/envoi ⇒ +1 ; réception ⇒ max(local, reçu)+1. Propriété : a → b ⇒ L(a) < L(b). Vectorielle : fusion max + incrément local ; V(a) < V(b) ⇔ a → b.

## Alternatives
Horloge physique + NTP, TrueTime, horloges hybrides (HLC).

## Limites
Lamport ne détecte pas la concurrence ; les vecteurs coûtent O(N) par message.

## Auto-évaluation
1. Pourquoi L(a) < L(b) n'implique-t-il pas a → b ?
2. Comment deux vecteurs prouvent-ils la concurrence ?
3. Que vaut l'ordre (lamport,id) à l'étape 1 ?
