# DevOps (§6)

## Schéma de déploiement (Compose, `make etape8`)
```mermaid
flowchart LR
  subgraph protocole
    P0 <--> P1 <--> P2 <--> P3 <--> P4 <--> P0
  end
  P0 & P1 & P2 & P3 & P4 -- philosopher-events --> K[(Kafka KRaft)]
  K --> M[monitor 8080]
  Master -- graph-tasks --> K -- graph-tasks --> W1 & W2 & W3
  W1 & W2 & W3 -- graph-results --> K --> Master
  Prom[Prometheus 9090] -. scrape /actuator/prometheus .-> P0 & M & Master & W1
  G[Grafana 3000] --> Prom
```

## Docker
Un `Dockerfile` multi-stage paramétré (`MODULE`) : build Maven + JDK 25, exécution JRE 25 alpine, utilisateur non-root, `HEALTHCHECK` sur `/actuator/health`. `depends_on: condition: service_healthy` partout.

## Kubernetes (Kustomize, kind) — **non vérifié ici** (kind/kubectl absents)
- `k8s/base` : namespace, ConfigMap (PEERS = DNS du Service headless), Secret, moniteur (Deployment + Service), philosophes (**StatefulSet** + Service headless), PodDisruptionBudget, probes liveness/readiness sur Actuator, requests/limits.
- StatefulSet et pas Deployment : identité réseau stable (`philosopher-N.philosopher`) et indice fixe (le pod N détient le jeton N au départ). Un Deployment donnerait des noms aléatoires.
- `overlays/dev` (images locales kind), `overlays/prod` (Kafka et ZooKeeper mono-nœud en StatefulSet, images GHCR).
- `make k8s-up` / `make k8s-down` (`scripts/k8s.sh`).

## CI/CD (GitHub Actions) — syntaxe YAML validée, **non exécuté** (ni `act` ni dépôt distant)
- `ci.yml` : push/PR, JDK 25, cache Maven, `verify -Pintegration` (Testcontainers), JaCoCo en artefact.
- `docker.yml` : sur tag, build+push GHCR (matrice de modules).
- `k8s-smoke.yml` : kind, déploiement, smoke test (dashboard répond et repas > 5).

## Observabilité
Métriques métier (Micrometer) : `diner_meals_total`, `diner_wait_seconds` (histogramme), `diner_messages_sent/received_total`, `diner_retransmissions_total`, `diner_tokens_ceded_total`, `diner_safety_violations_total`, `graph_tasks_total`. Grafana : datasource et dashboard **provisionnés** (aucune configuration manuelle). Logs JSON avec MDC.

## Pannes
`restart: unless-stopped`, `scripts/chaos.sh` (tue un philosophe ou un worker au hasard puis le redémarre).
Scénario : `make etape8` ; ouvrir Grafana (3000) et le dashboard (8080) ; `./scripts/chaos.sh 20`. Observer : philosophe tué = ses messages disparaissent, retransmissions en hausse (Grafana), s'il détenait un jeton ses demandeurs attendent (attente p95 monte) ; au redémarrage il revient avec **ses jetons perdus** (état en mémoire : limite de l'étape 4) ; un worker tué : Kafka rééquilibre ses partitions, `retries`/`speculative` du job montent.

## Reproductibilité et limites
Versions fixées (parent POM), images épinglées. Limites : compose et Kubernetes non lancés dans l'environnement de génération (plugin `docker compose` absent) ; Kafka mono-nœud ; pas de traçage distribué ; pas de TLS.
