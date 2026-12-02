# Étape 7 — Master–Worker sur un graphe

## Lancer
`make etape7` : master 8100 (page de jobs), workers 8101 à 8103, moniteur 8080.

```bash
curl -XPOST localhost:8100/api/jobs/degrees -H 'Content-Type: application/json' \
  -d '{"graph":{"generator":"ba","n":300000,"k":3,"seed":1},"partitions":12}'
curl localhost:8100/api/jobs/job-1
curl -XPOST localhost:8100/api/jobs/reach -H 'Content-Type: application/json' \
  -d '{"graph":{"generator":"er","n":50000,"m":200000,"seed":3},"source":0,"target":777}'
curl localhost:8100/api/workers
docker compose -f etape-07-master-worker/docker-compose.yml kill worker-2     # pendant un job : relance/spéculation
curl -XPOST 'localhost:8101/admin/delay?ms=3000'                               # worker lent
```
## Observer
`retries`, `speculative`, `lateDuplicates` du job ; le résultat reste identique (sumInDegree = nombre d'arêtes).
## Bench
`make bench` → `bench/results.csv`, `time.png`, `speedup.png`, `efficiency.png` ; analyse dans `docs/performances.md`.
