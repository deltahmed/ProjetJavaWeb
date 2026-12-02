# ZooKeeper et Curator (étape 5)

## Définition
Service de coordination répliqué (ZAB) : znodes, sessions, watches.

## Intuition
Verrou distribué par znodes éphémères séquentiels ; libération automatique à l'expiration de session.

## Dans notre projet
`ZkForkAccess` : `InterProcessMutex` par fourchette, ordre croissant, `ConnectionStateListener`, fencing token.

## Fonctionnement interne (grandes lignes)
Écritures via le leader, validées au quorum ; recette de verrou : créer un znode séquentiel, surveiller le prédécesseur.

## Alternatives
etcd (Raft), Consul, verrous Redis (Redlock, discuté), bases de données.

## Limites
Dépendance d'infrastructure ; session expirée pendant le repas ⇒ fencing nécessaire.

## Auto-évaluation
1. Pourquoi un znode éphémère ?
2. Comment évite-t-on l'effet de troupeau ?
3. Pourquoi 2f+1 nœuds ?
