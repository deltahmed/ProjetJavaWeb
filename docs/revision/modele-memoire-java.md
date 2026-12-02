# Modèle mémoire Java et visibilité

## Définition
Règles qui disent quelles écritures un thread voit d'un autre.

## Intuition
Sans synchronisation, compilateur et processeur peuvent réordonner et garder des valeurs en cache.

## Dans notre projet
`NaiveForkTable`/`FailleHashMapTest` : HashMap partagée non synchronisée ⇒ écritures perdues. Les verrous créent le happens-before.

## Fonctionnement interne (grandes lignes)
happens-before : unlock→lock, écriture→lecture volatile, start/join. Atomicité ≠ visibilité.

## Alternatives
volatile, Atomic*, ConcurrentHashMap, VarHandle.

## Limites
Les défauts sont non déterministes : l'absence d'échec ne prouve rien.

## Auto-évaluation
1. Qu'est-ce que happens-before ?
2. Pourquoi FailleHashMapTest utilise-t-il assumeTrue ?
3. Atomicité et visibilité sont-elles équivalentes ?
