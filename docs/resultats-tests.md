# Résultats des tests

Commande : `./mvnw verify -Pintegration` (JDK 25, 14 threads logiques) — **BUILD SUCCESS en ≈ 87 s** (durée mur), 0 échec, 0 erreur.

## Nombre de tests (surefire, `-Pintegration`)
| Module | Tests | Couverture lignes (JaCoCo) |
|---|---|---|
| commun-core | 22 | 62,7 % |
| monitor-service | 24 | 77,4 % |
| étape 1 philosopher | 2 | 76,9 % |
| étape 2 superviseur / philosophe | 11 / 3 | 87,1 % / 76,2 % |
| étape 3 superviseur / philosophe | 290 / 3 | 90,6 % / 85,7 % |
| étape 4 philosophe | 55 | 98,4 % |
| étape 5 ZooKeeper | 6 | 46,7 % (config Spring non couverte) |
| étape 6 campagne | 7 | — |
| étape 7 graph-compute | 13 | 61,1 % |
| étape 8 philosophe | 18 | 45,4 % |
| **Total** | **431** (dont 275 répétitions de concurrence) | |

## Ce qu'on observe
- **Concurrence** : `PairCourseConcurrencyTest` : sans verrou la violation apparaît 20 fois sur 20 ; avec verrou 0 sur 200 ; équitable 0 sur 50 ; deux répliques avec verrou : violation.
- **Réseau simulé** : 21 exécutions (pertes 20 %, doublons 20 %, désordre) : invariants vérifiés après chaque pas, tous mangent ; 40 repas chacun à l'équité près.
- **Cluster en mémoire** : 5 nœuds, pertes 20 % : sûreté ok, vivacité rétablie ; pause d'un philosophe : les autres mangent ; **limite** : détenteur mort ⇒ P1 n'a jamais mangé (montré, pas masqué).
- **HTTP** : `FiveNodesIT` (5 services + moniteur), latence 150 ms sur un nœud : correct, plus lent.
- **WireMock** : 500 ×2 puis 200 ⇒ ACK après 3 essais ; pair en erreur ⇒ abandon sans ACK puis reprise ; connexion coupée ⇒ retentée ; réponse > timeout ⇒ échec.
- **Toxiproxy** : latence 800 ms, bande passante 2 Ko/s, coupure 5 s d'un nœud : sûreté toujours ok, repas reprennent.
- **ZooKeeper** : 5 philosophes (`ordered` et `multi`), jamais 2 détenteurs, expiration de session ⇒ libération, perte de session détectée, fencing token croissant.
- **Master-Worker** : degrés distribués = séquentiels (1 à 16 partitions, ER et BA) ; BFS = BFS séquentiel sur 200 graphes (jqwik) ; worker tué ⇒ relances ; worker lent ⇒ spéculation et doublon ignoré.
- **Docker** (hors suite Maven) : étape 3 sans verrou ⇒ alertes de sûreté ; étapes 3/4/5/8 : aucune alerte, Jain ≥ 0,999 ; leader ZK arrêté et philosophe arrêté : service continu (étape 5).

## Limites
Aucune couverture d'entrelacements ; vivacité non prouvée ; une machine ; couverture basse sur le câblage Spring. Voir `docs/analyse-tests.md`.

## Historique d'un piège
Les classes `*IT` n'étaient pas exécutées par surefire (pattern par défaut `*Test`) : elles ont été ajoutées aux `includes` du POM parent, ce qui a fait apparaître puis corriger un problème de ports (propriétés par défaut masquées par `application.properties`).
