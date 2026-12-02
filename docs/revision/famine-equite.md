# Famine et équité

## Définition
Famine : un acteur n'est jamais servi. Équité : chacun est servi en un temps borné.

## Intuition
Distinguer progrès global (pas d'interblocage) et progrès individuel.

## Dans notre projet
`FairForkTable` (FIFO), priorité (ts,id) du protocole, FIFO des znodes ZooKeeper. Indice de Jain dans `InvariantChecker.jainIndex`.

## Fonctionnement interne (grandes lignes)
Jain J=(Σx)²/(nΣx²) ; attente moyenne/maximale ; files FIFO ; priorité par âge (horodatage).

## Alternatives
Vieillissement (aging), verrous équitables.

## Limites
L'équité des jetons est celle de l'ordre reçu ; un retard réseau peut laisser passer une demande plus récente.

## Auto-évaluation
1. Comment calcule-t-on l'indice de Jain ?
2. Pourquoi le verrou simple n'empêche-t-il pas la famine ?
3. Quelle hypothèse faut-il pour borner l'attente ?
