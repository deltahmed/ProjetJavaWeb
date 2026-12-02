# Comparaison étape 4 (jetons) et étape 5 (ZooKeeper)

Scénario identique : 5 philosophes, pense 100–500 ms, mange 100–400 ms, `least-contended`, graine 42, Docker, fenêtre ≈ 60 s (indicatif : une seule exécution, JVM démarrées avec quelques secondes d'écart).

| Mesure | Étape 4 (jetons HTTP) | Étape 5 (ZooKeeper) |
|---|---|---|
| Repas (≈60 s) | 336 | 298 |
| Attente moyenne (HUNGRY→EATING) | 225 ms | 376 ms |
| Attente max | 2739 ms | 1561 ms |
| Indice de Jain | 0,9996 | 0,9995 |
| Messages / repas | 14,3 (mesurés par le moniteur) | n/a côté philosophe : ≈ 8 à 12 opérations ZK (create, getChildren+watch, delete par verrou) |
| Panne d'un philosophe | fourchettes/jetons perdus (si détenteur) | **libération auto** par expiration de session (~6 s) |
| Panne du coordinateur | pas de coordinateur | leader ZK arrêté : réélection, service continu |
| Partition réseau | sûreté OK, vivacité suspendue | côté minoritaire : session perdue ⇒ plus de verrous (sûreté OK) ; côté majoritaire continue |

Latence p95 non mesurée avec précision (seulement moyenne et max dans le moniteur) : limite de cette comparaison.

## Analyse qualitative
| Critère | Jetons | ZooKeeper |
|---|---|---|
| Complexité à écrire | élevée (protocole, preuves, retransmissions) | faible (recette Curator) |
| Infrastructure | aucune | ensemble ZK (3 nœuds) à exploiter |
| Tolérance aux pannes | panne d'un détenteur = jeton perdu | élégante : sessions, quorum |
| Sûreté | prouvée à la main, testée | déléguée à ZAB, **mais** piège de la session expirée (fencing) |
| Équité | `(ts, id)` | FIFO des znodes séquentiels |
| Quand choisir | pas d'infra, contrainte pédagogique, pairs autonomes | production : sessions et détection de panne fiables |
