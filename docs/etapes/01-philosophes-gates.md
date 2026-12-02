# Étape 1 — Philosophes gâtés (§1 du sujet)

## Ce qui a été fait
- `commun-core` : `LamportClock`, `VectorClock`, `PhilosopherEvent`, `EventType`, `EventEmitter`, `HttpEventPublisher` (asynchrone, non bloquant), `Philosopher` (boucle PENSE → A FAIM → MANGE), `InvariantChecker`.
- `etape-01…/philosopher-service` : assemblage Spring de la boucle avec `NoForks` (aucune ressource partagée), `GET /api/state`, `POST /api/pause`, `POST /api/resume`.
- `commun/monitor-service` : réception, historique trié par `(lamport, id)`, vues, SSE, tableau de bord.

## Choix et pourquoi
| Choix | Pourquoi | Alternative écartée |
|---|---|---|
| Boucle dans `commun-core`, stratégie d'accès `ForkAccess` | Seule la manière d'obtenir les fourchettes change d'une étape à l'autre | Réécrire la boucle à chaque étape |
| Tout le non-déterminisme injecté (`Clock`, `RandomGenerator`, `Sleeper`) | Tests unitaires instantanés, sans `Thread.sleep` | `Thread.sleep` dans les tests |
| Graine mélangée à l'id | Reproductible, mais chaque philosophe a sa suite | Une graine identique (philosophes synchrones) |
| `EATING` émis après l'acquisition, `DONE` avant la libération | L'intervalle [EATING, DONE] est inclus dans la possession réelle : pas de faux positif de violation | Émettre autour des appels |

## Concepts
- **Horloge de Lamport** : `a → b ⇒ L(a) < L(b)`, la réciproque est fausse. À l'étape 1 les philosophes ne communiquent pas : leurs horloges sont indépendantes, donc l'ordre total `(lamport, id)` du moniteur **n'a aucune valeur causale entre philosophes** ; il est seulement déterministe et cohérent avec l'ordre local de chacun.
- **Pourquoi pas Lamport pour détecter la concurrence** : deux événements concurrents peuvent avoir L(a) < L(b) ; il faut des horloges vectorielles (`VectorClock`, utilisées pour l'analyse des traces).
- **Thread-safety** : le moniteur reçoit des POST concurrents ; `EventStore` est synchronisé et idempotent (clé philosophe+lamport).

## Pièges
1. `spring-boot-maven-plugin` remplace le jar du moniteur : classifier `exec` (voir decisions D3).
2. MockMvc ne déclare pas le charset des ressources statiques : le test décode en UTF-8.

## Observer
`make etape1`, puis http://localhost:8080 : plusieurs philosophes « mangent » en même temps, les repas sont équilibrés (indice de Jain ≈ 1), aucune alerte. Cela démontre l'absence de contention, donc l'absence de problème de coordination.
