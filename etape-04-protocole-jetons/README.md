# Étape 4 — Protocole distribué par jetons

Aucun superviseur : chaque philosophe est un microservice qui gère son jeton et échange des messages HTTP.

```mermaid
flowchart LR
  P0 <--> P1 <--> P2 <--> P3 <--> P4 <--> P0
  P0 & P1 & P2 & P3 & P4 -. "événements" .-> M[monitor :8080]
```

## Lancer
```bash
make etape4
```
Dashboard http://localhost:8080 ; nœuds sur 8081 à 8085.

## Ce qu'il faut observer
- Les **jetons** circulent (vue jetons : détenteur, version, en transit), aucune alerte de sûreté ni d'interblocage.
- Repas équitables (indice de Jain ≈ 1), ~14 messages par repas.
- Latence sur un nœud : `curl -XPOST 'localhost:8082/admin/latency?ms=300'` → correct, plus lent.
- Pertes : `curl -XPOST 'localhost:8082/admin/drop-rate?p=0.3'` → retransmissions, toujours correct.

## Endpoints
`POST /protocol/request|token|release` · `GET /api/state` · `POST /admin/pause|resume|latency?ms=|drop-rate?p=`
```bash
curl localhost:8081/api/state
```

## Paramètres
`STRATEGY` (ring|random|least-contended), `RETRANSMIT_MS`, `MAX_RETRIES`, durées (`.env`).

## Limites
Un nœud qui tombe **définitivement** avec un jeton le fait perdre (vivacité, pas sûreté) : voir `docs/protocole.md` §9 et l'étape 5.
