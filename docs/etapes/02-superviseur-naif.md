# Étape 2 — Superviseur naïf (§2 du sujet)

## Ce qui a été fait
- `supervisor-service` : `NaiveForkTable` (`HashMap` ordinaire, non synchronisée) et `ForkController` (`GET /api/forks`, `GET /api/forks/{id}`, `POST /api/forks/{id}/acquire|release`, 200 ou 409).
- `philosopher-service` : `NaiveSupervisorForkAccess` : « disponible ? » puis « acquire » pour la gauche, délai configurable, puis la droite.
- Moniteur : vue des fourchettes et détection d'interblocage par cycle dans le graphe d'attente.
- 7 failles recensées par des tests (`Faille*Test`) ; voir [failles-etape-2.md](../failles-etape-2.md).

## Choix et pourquoi
| Choix | Pourquoi | Alternative écartée |
|---|---|---|
| Naïveté exigée : aucune vérification globale | Le sujet le demande ; c'est ce qui fait apparaître les failles | Superviseur « malin » (ferait disparaître l'objet de l'étape) |
| Fenêtre de course configurable | Rend le TOCTOU reproductible en test et en démo | Compter sur la chance |
| Tests qui constatent la faille | Documentent le défaut de façon exécutable | Tests ignorés ou commentés |
| Orchestration par `CyclicBarrier` / `CountDownLatch` | Entrelacement fatal déterministe | `Thread.sleep` (fragile) |
| Le moniteur n'alerte qu'un cycle vu à deux calculs consécutifs | Évite un faux positif sur un cycle transitoire | Alerte immédiate |

## Concepts
- **Conditions de Coffman** : exclusion mutuelle, détention et attente, absence de préemption, attente circulaire. Les quatre sont réunies ; en briser une suffit.
- **TOCTOU** : l'état vérifié n'est plus celui sur lequel on agit.
- **Modèle mémoire Java** : sans *happens-before* (verrou, `volatile`, `ConcurrentHashMap`), aucune garantie de visibilité ni d'atomicité.
- **Threads virtuels** : ne rendent pas le code thread-safe ; ils multiplient même les requêtes concurrentes.

## Pièges rencontrés
1. Le test d'interblocage échouait de temps en temps… à cause de la `HashMap` elle-même (écritures simultanées des 5 « gauches » perdues). Les 5 gauches sont désormais prises séquentiellement dans le test : on constate l'interblocage, pas une autre faille.
2. Dans Docker, les démarrages décalés des JVM retardent l'interblocage (voir failles-etape-2.md).

## Observer
`make demo-interblocage` : au bout de quelques dizaines de secondes, tous les philosophes sont « a faim », aucun repas ne progresse, et l'alerte **Interblocage : cycle P0 → P1 → P2 → P3 → P4 → P0** apparaît.
