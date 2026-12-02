---
title: "Le dîner des philosophes en microservices"
---
# 1. Introduction
Le dîner des philosophes illustre l'exclusion mutuelle, l'interblocage et la famine. Nous le réalisons en 8 étapes, du cas sans contention à un système distribué observable (Kafka, Prometheus, Kubernetes), en cherchant à pouvoir **expliquer chaque ligne**. Java 25, Spring Boot 4.1.2, threads virtuels, Maven multi-modules ; seul Docker est requis pour tout lancer.

# 2. Architecture globale
```mermaid
flowchart LR
  subgraph Philosophes
    P0 --- P1 --- P2 --- P3 --- P4 --- P0
  end
  Philosophes -->|événements HTTP ou Kafka| M[Moniteur + dashboard]
  Philosophes -.->|étape 5| ZK[(ZooKeeper x3)]
  MW[Master + Workers] --- K[(Kafka)]
```
`commun-core` (horloges, événements, boucle du philosophe, invariants) est réutilisé par toutes les étapes ; le moniteur commun évolue de façon rétrocompatible.

# 3. Étapes
**Étape 1 — gâtés.** Philosophes indépendants : tous mangent ensemble. Les horloges de Lamport sont locales : l'ordre (lamport,id) du moniteur n'a pas de valeur causale entre philosophes.
**Étape 2 — superviseur naïf.** `HashMap` non synchronisée, vérifier-puis-écrire. 7 failles constatées par des tests (interblocage, TOCTOU, vol, famine, panne, SPOF, modèle mémoire).
**Étape 3 — section critique.** Paire en une requête ; `ForkTable` en 3 variantes. Verrou ⇒ plus de violation (200 répétitions, 200 threads) ; équitable ⇒ FIFO ; limite : un verrou ne vaut que dans une JVM.
**Étape 4 — jetons.** Protocole sans superviseur : jeton par fourchette versionné, demandes diffusées, priorité (ts,id), acquisition ordonnée, transfert fiable. Moteur pur + acteur. 14,3 messages/repas, Jain 0,9986 mesurés.
**Étape 5 — ZooKeeper.** Znodes éphémères séquentiels via Curator, ordre croissant, fencing token. Réélection du leader et libération automatique vérifiées.
**Étape 6 — tests.** Pyramide ; WireMock, Toxiproxy, réseau simulé, analyse de traces ; limites.
**Étape 7 — Master-Worker.** Partitionnement par hachage, degrés exacts, BFS BSP, relance et spéculation ; la distribution n'est pas rentable pour ce calcul.
**Étape 8 — DevOps.** Kafka KRaft, métriques, logs JSON, Kubernetes, CI.

# 4. Le protocole conçu
Voir `docs/protocole.md` : messages REQUEST/TOKEN/RELEASE, invariants I1–I3, preuves de sûreté, d'absence d'interblocage (ordre des ressources) et d'équité, limite de la perte de jeton.

# 5. Comparaison avec ZooKeeper
Voir `docs/comparaison-zookeeper.md` : 336 repas (jetons) contre 298 (ZK) sur 60 s ; ZK libère automatiquement les verrous d'un philosophe en panne, pas les jetons.

# 6. Stratégie de tests
Voir `docs/analyse-tests.md` et `docs/resultats-tests.md`. Les tests montrent la présence de bogues, pas leur absence.

# 7. Master-Worker et performances
Voir `docs/performances.md`.

# 8. DevOps
Voir `docs/devops.md`.

# 9. Difficultés rencontrées
- **Tests `*IT` jamais lancés** : surefire ne les incluait pas ; découvert tard, corrigé dans le POM parent, puis des erreurs de port masquées par `application.properties` ont été corrigées (arguments de ligne de commande).
- **`FailleHashMapTest` bloquait la JVM** : la HashMap corrompue provoque une boucle ; threads daemon et `join` borné.
- **ts = 0 pris pour « déjà servi »** dans le moteur : l'horodatage d'une demande est maintenant strictement supérieur à tout ce qui a été vu.
- **Test flaky `ProtocolNodeUnitTest`** : vérification `times(1)` alors que deux diffusions ont lieu.
- **Plusieurs `application.properties`** sur un même classpath (module de tests).
- **Démo d'interblocage probabiliste** à cause des démarrages décalés.

# 10. Limites et perspectives
Perte de jeton, état volatil, absence de preuve formelle (TLA+ esquissé), compose/Kubernetes/CI non exécutés ici, pas de traçage distribué, BFS bidirectionnel non fait, mesures sur une machine. Perspectives : persistance + consensus pour régénérer les jetons, fencing côté ressource, Protobuf, partitions résidentes.

# 11. Références
Lamport (1978) ; Dijkstra (1971) ; Chandy & Misra (1984) ; Ricart & Agrawala (1981) ; Suzuki & Kasami (1985) ; Hunt et al., ZooKeeper (2010) ; Ongaro & Ousterhout, Raft (2014) ; Kleppmann, *Designing Data-Intensive Applications* ; Fischer, Lynch, Paterson (1985).
