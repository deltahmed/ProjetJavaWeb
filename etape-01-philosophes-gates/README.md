# Étape 1 — Philosophes gâtés

Cinq philosophes indépendants (un microservice chacun) et un moniteur. Aucune ressource partagée : tous peuvent manger en même temps.

```mermaid
flowchart LR
  P0 & P1 & P2 & P3 & P4 -- "POST /api/events (HUNGRY, EATING, DONE)" --> M[monitor-service :8080]
  M -- SSE --> B[Navigateur]
```

## Lancer
```bash
make etape1          # ou ./scripts/etape.sh 1
```
Dashboard : http://localhost:8080 — philosophes sur 8081 à 8085.

## Ce qu'il faut observer
- Plusieurs philosophes à l'état « mange » au même instant (aucune exclusion).
- Un historique ordonné par horloge de Lamport — mais sans valeur causale entre philosophes (horloges indépendantes).
- Indice de Jain proche de 1, aucune alerte.

## Endpoints
```bash
curl localhost:8081/api/state          # état du philosophe P0
curl -X POST localhost:8081/api/pause  # le met en pause
curl -X POST localhost:8081/api/resume
curl localhost:8080/api/stats          # repas, attente, indice de Jain
curl localhost:8080/api/philosophers
curl localhost:8080/api/history
```

## Paramètres (fichier `.env`)
`SEED`, `THINK_MIN_MS`, `THINK_MAX_MS`, `EAT_MIN_MS`, `EAT_MAX_MS`.

## Limites
Aucune coordination : ce n'est pas le problème du dîner des philosophes, c'est son absence de problème. Voir l'étape 2.
