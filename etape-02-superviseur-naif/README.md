# Étape 2 — Superviseur naïf

Un superviseur central tient l'état des fourchettes dans une `HashMap` non synchronisée. Les philosophes lui demandent une fourchette à la fois.

```mermaid
flowchart LR
  P0 & P1 & P2 & P3 & P4 -- "GET/POST /api/forks/{id}" --> S[supervisor-service :8090]
  P0 & P1 & P2 & P3 & P4 -- événements --> M[monitor-service :8080]
```

## Lancer
```bash
make etape2              # comportement normal (interblocage possible mais lent)
make demo-interblocage   # délais réglés pour interbloquer en quelques dizaines de secondes
```

## Ce qu'il faut observer
- Avec `demo-interblocage` : tous les philosophes « ont faim », plus aucun repas, et l'alerte **DEADLOCK** avec le cycle du graphe d'attente. Démontre les 4 conditions de Coffman.
- Parfois, sur le même run, des alertes de **sûreté** (deux philosophes mangent avec la même fourchette) : la course TOCTOU.
- Repas inégaux (indice de Jain < 1) : famine.

## Endpoints
```bash
curl localhost:8090/api/forks
curl localhost:8090/api/forks/0
curl -XPOST localhost:8090/api/forks/0/acquire -H 'Content-Type: application/json' -d '{"philosopherId":"P0"}'
curl -XPOST localhost:8090/api/forks/0/release -H 'Content-Type: application/json' -d '{"philosopherId":"P3"}'  # vol !
```

## Paramètres
`DELAY_BETWEEN_FORKS_MS`, `RACE_WINDOW_MS`, durées de réflexion/repas (`.env`).

## Limites connues
Superviseur volontairement défectueux : voir [docs/failles-etape-2.md](../docs/failles-etape-2.md). L'interblocage est probabiliste en démonstration.
