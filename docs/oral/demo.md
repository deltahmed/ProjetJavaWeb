# Scénario de démonstration (commandes exactes)

Avant : `make down`. Dashboard : http://localhost:8080.

## 1. Interblocage (étape 2)
`make demo-interblocage` → attendre 30 à 90 s → alerte **DEADLOCK** et cycle P0→P1→P2→P3→P4→P0. Dire : 4 conditions de Coffman.
**Plan B** : `docs/oral/secours/interblocage.png` et le test `FailleInterblocageTest` (`./mvnw test -pl etape-02-superviseur-naif/supervisor-service`).

## 2. Course puis correction (étape 3)
`make etape3-sans-verrou` → alerte rouge de sûreté. Puis `make etape3-avec-verrou` → aucune alerte, Jain ≈ 1.
**Plan B** : `PairCourseConcurrencyTest` (constate la violation, 20/20).

## 3. Protocole à jetons sous charge (étape 4)
`make etape4` → vue des jetons, ~14 messages/repas.
Latence : `curl -XPOST 'localhost:8082/admin/latency?ms=300'` → plus lent mais correct.
Pertes : `curl -XPOST 'localhost:8082/admin/drop-rate?p=0.3'` puis `?p=0`.
**Plan B** : `SimulatedNetworkTest`, trace `docs/oral/secours/trace-etape4.json` (`curl localhost:8080/api/trace.json > …`).

## 4. Panne d'un philosophe : étape 4 puis 5
Étape 4 : `docker compose -f etape-04-protocole-jetons/docker-compose.yml stop philosopher-3` → s'il détenait des jetons, ses demandeurs finissent par attendre (limite).
Étape 5 : `make etape5`, puis `docker compose -f etape-05-zookeeper/docker-compose.yml stop philosopher-3` → les autres continuent (libération auto par expiration de session, ~6 s).
Leader ZK : `docker compose -f etape-05-zookeeper/docker-compose.yml exec zk1 zkServer.sh status` puis stop du leader → réélection.
Znodes : `docker compose -f etape-05-zookeeper/docker-compose.yml exec zk1 zkCli.sh ls /diner/forks/0`.
**Plan B** : captures de `docs/oral/secours/`, `ZkForkAccessIT`.

## 5. Master-Worker avec worker tué (étape 7)
`make etape7` ; http://localhost:8100 (job degrés BA 300 000). `docker compose -f etape-07-master-worker/docker-compose.yml kill worker-2` pendant le job ; montrer `retries`/`speculative` et le résultat identique.
**Plan B** : `FaultToleranceTest`.

## 6. Grafana (étape 8)
`make etape8` → http://localhost:3000 (dashboard « Dîner des philosophes ») ; `./scripts/chaos.sh 20` ; observer retransmissions et attente p95.
**Plan B** : captures dans `docs/oral/secours/`, `curl localhost:8081/actuator/prometheus`.
