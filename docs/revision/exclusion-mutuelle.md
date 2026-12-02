# Exclusion mutuelle et sections critiques

## Définition
Garantir qu'au plus un acteur utilise une ressource à la fois.

## Intuition
Une section critique est la portion de code qui accède à la ressource ; vérifier+agir doit y être indivisible.

## Dans notre projet
Étape 3 : `LockedForkTable` (ReentrantLock + tryLock), `UnsafeForkTable` (course), `FairForkTable` (FIFO). Étape 4 : un jeton par fourchette. Étape 5 : `InterProcessMutex`.

## Fonctionnement interne (grandes lignes)
Verrou local (mémoire d'un processus) ; verrou distribué (consensus/coordinateur) ; jeton (détention = droit).

## Alternatives
synchronized, CAS, sémaphores, moniteurs ; Ricart-Agrawala, Suzuki-Kasami.

## Limites
Un verrou local ne protège que sa JVM ; un jeton peut être perdu ; un verrou distribué dépend de sessions/leases.

## Auto-évaluation
1. Pourquoi deux CAS ne rendent-ils pas la paire atomique ?
2. Pourquoi le verrou ne vaut que dans une JVM ?
3. Où se situe la section critique dans le protocole à jetons ?
