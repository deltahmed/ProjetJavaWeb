# Étape 3 — Section critique

Le philosophe demande ses deux fourchettes **en une seule requête** ; le superviseur réserve la paire ou refuse.

```mermaid
flowchart LR
  P0 & P1 & P2 & P3 & P4 -- "POST /api/forks/acquire-pair" --> S["supervisor-service :8090<br/>ForkTable (profil)"]
  P0 & P1 & P2 & P3 & P4 -- événements --> M[monitor :8080]
```

## Lancer
```bash
make etape3-sans-verrou   # course : le dashboard affiche une alerte de SÛRETÉ
make etape3-avec-verrou   # section critique : plus aucune alerte, plus d'interblocage
make etape3-equitable     # + file FIFO : pas de famine
```

## Ce qu'il faut observer
- **sans-verrou** : alerte rouge « Fourchette k utilisée en même temps par Pa et Pb » (exclusion mutuelle violée par TOCTOU).
- **avec-verrou** : aucune alerte, aucun interblocage (« détention et attente » cassée), indice de Jain proche de 1.
- Les deux répliques du superviseur (test `PairCourseConcurrencyTest`) montrent que le verrou ne vaut que dans une JVM.

## Endpoints
```bash
curl localhost:8090/api/forks
curl -XPOST localhost:8090/api/forks/acquire-pair -H 'Content-Type: application/json' -d '{"philosopherId":"P0"}'
curl -XPOST localhost:8090/api/forks/release-pair -H 'Content-Type: application/json' -d '{"philosopherId":"P0"}'
```

## Paramètres
`VARIANTE` (profil), `RACE_WINDOW_MS`, `supervisor.lock-timeout-ms`, `supervisor.waiter-ttl-ms`, durées (`.env`).

## Limites
Superviseur = point unique de défaillance ; fourchette d'un philosophe en panne perdue (pas de bail) ; un verrou ne vaut que dans une JVM.
