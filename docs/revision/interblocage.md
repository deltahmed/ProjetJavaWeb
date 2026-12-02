# Interblocage (deadlock) et conditions de Coffman

## Définition
Situation où des acteurs s'attendent mutuellement pour toujours.

## Intuition
Quatre conditions simultanées : exclusion mutuelle, détention et attente, pas de préemption, attente circulaire.

## Dans notre projet
Étape 2 : tous prennent leur gauche (`FailleInterblocageTest`, `DeadlockDetector` du moniteur). Étape 3 : paire atomique. Étapes 4-5 : acquisition en ordre croissant.

## Fonctionnement interne (grandes lignes)
Détection : cycle dans le graphe d'attente. Prévention : casser une condition (ordre des ressources, tout-ou-rien, préemption).

## Alternatives
Algorithme du banquier (évitement), timeouts, détection puis abandon d'un participant.

## Limites
La détection du moniteur dépend d'événements retardés (cycle persistant sur deux calculs).

## Auto-évaluation
1. Quelle condition la paire atomique casse-t-elle ?
2. Pourquoi l'ordre croissant exclut-il tout cycle ?
3. Un cycle est-il suffisant pour conclure à l'interblocage ?
