# Étape 5 — ZooKeeper

```mermaid
flowchart LR
  P0 & P1 & P2 & P3 & P4 --> ZK[(ZooKeeper 3 nœuds)]
  P0 & P1 & P2 & P3 & P4 -.événements.-> M[monitor :8080]
```
## Lancer
`make etape5` (ZooKeeper 2181 à 2183, dashboard 8080, philosophes 8081 à 8085)

## Démos
```bash
docker compose -f etape-05-zookeeper/docker-compose.yml exec zk1 zkCli.sh ls /diner/forks/0     # znodes en direct
docker compose -f etape-05-zookeeper/docker-compose.yml stop zk3                               # (ou le leader) réélection
docker compose -f etape-05-zookeeper/docker-compose.yml stop philosopher-3                     # libération auto
curl localhost:8081/api/state                                                                  # fencing token
```
## Observer
Aucune alerte, repas équitables, même après arrêt du leader ZK ou d'un philosophe (comparer avec l'étape 4).

## Paramètres
`LOCK_MODE` (ordered|multi), `STRATEGY`, `LOCK_TIMEOUT_MS`, `SESSION_TIMEOUT_MS`.

## Limites
Dépendance à ZooKeeper ; pas de fencing côté ressource ; compose non vérifié (images vérifiées via docker run).
