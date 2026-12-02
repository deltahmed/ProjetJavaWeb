# Consensus (Paxos, Raft, ZAB)

## Définition
Faire s'accorder des nœuds sur une valeur malgré des pannes.

## Intuition
Nécessaire pour régénérer un jeton perdu sans en créer deux, élire un leader, ordonner des écritures.

## Dans notre projet
Utilisé indirectement : ZooKeeper (ZAB), Kafka KRaft (Raft). Notre protocole en est explicitement dépourvu : c'est sa limite.

## Fonctionnement interne (grandes lignes)
Quorum majoritaire, leader, termes/époques ; FLP : impossible de garantir à la fois sûreté et vivacité en asynchrone avec une panne.

## Alternatives
Paxos, Raft, ZAB, Viewstamped Replication.

## Limites
Latence d'un aller-retour au quorum ; disponibilité réduite sans majorité.

## Auto-évaluation
1. Pourquoi mort et lent sont-ils indiscernables ?
2. Que dit FLP ?
3. Pourquoi une majorité ?
