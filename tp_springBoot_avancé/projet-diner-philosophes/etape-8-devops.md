# Étape 8 — DevOps : conteneurs, Kafka, Kubernetes, CI/CD, observabilité

## 1. Docker
**Dockerfile multi-stage** paramétré (`--build-arg MODULE=…`) : stage 1 Maven + JDK 25 compile, stage 2 JRE 25 alpine copie le jar seul. Intérêts : image petite (pas de JDK/Maven/sources), build reproductible sans JDK local. **Utilisateur non-root** (réduit l'impact d'une compromission) et **HEALTHCHECK** sur `/actuator/health`. Compose : `depends_on: condition: service_healthy` ordonne le démarrage selon la santé réelle (pas « conteneur lancé »). Le même fichier `.env` règle durées, graine, timeouts.

## 2. Kafka (mode KRaft)
**Journal distribué** : un topic est découpé en **partitions** (journaux ordonnés, répliqués). Un message a une **clé** ; `hash(clé) → partition`.
- **Ordre garanti seulement par partition** : chaque partition est un journal indépendant lu en parallèle. Clé = `philosopherId` ⇒ les événements d'un philosophe restent ordonnés ; entre philosophes l'ordre vient des horloges de Lamport.
- **Groupe de consommateurs** : les membres se partagent les partitions (une partition = un consommateur du groupe) ; si un membre tombe, Kafka **rééquilibre**.
- **Offset** : position de lecture ; **commit après traitement** ⇒ *au moins une fois* (pas de perte, doublons possibles ⇒ idempotence).
- **KRaft** : Raft intégré à Kafka, plus de ZooKeeper.
Usage : `philosopher-events` (philosophes → moniteur, profil `kafka`, producteur à `max.block.ms` court : un philosophe n'attend jamais Kafka), `graph-tasks`/`graph-results` (Master-Worker).
**Pourquoi le protocole à jetons reste en HTTP** : contrainte du sujet et échange synchrone avec accusé (2xx). Kafka apporte découplage (le moniteur peut tomber), persistance, rejeu (`earliest`), plusieurs consommateurs.

## 3. Kubernetes (Kustomize, kind)
- **StatefulSet + Service headless** pour les philosophes : identité réseau **stable** (`philosopher-0.philosopher`), l'indice du pod = indice du philosophe = jeton d'origine. Un Deployment donnerait des noms aléatoires. Le DNS stable sert de **découverte des pairs** (`PEERS` dans un ConfigMap).
- Moniteur : Deployment + Service. Kafka/ZooKeeper : StatefulSet simples (overlay prod).
- **ConfigMap** (paramètres) / **Secret** (identifiants) ; **probes** liveness (redémarrer si bloqué) et readiness (pas de trafic tant que non prêt) sur Actuator ; **requests** (réservation) et **limits** (plafond) ; **PodDisruptionBudget** `maxUnavailable: 1` (un jeton perdu bloque ses demandeurs).
- **Kustomize** : `base` + `overlays` (dev, prod) sans duplication.
Non exécuté dans l'environnement (kind/kubectl absents) : manifestes écrits, YAML validé.

## 4. CI/CD (GitHub Actions)
`ci.yml` (push/PR : JDK 25, cache Maven, `verify -Pintegration` avec Testcontainers, JaCoCo en artefact) · `docker.yml` (sur tag : build + push GHCR, matrice de modules) · `k8s-smoke.yml` (cluster kind, déploiement, smoke test : le dashboard répond et des repas ont lieu). YAML valide, non exécuté.

## 5. Observabilité
**Trois signaux** : métriques (quoi), logs (pourquoi), traces (où).
- **Métriques** (Micrometer → `/actuator/prometheus`) : `diner_meals_total`, `diner_wait_seconds` (**histogramme**, permet `histogram_quantile` p95 — impossible avec une moyenne), `diner_messages_sent/received_total`, `diner_retransmissions_total`, `diner_tokens_ceded_total`, `graph_tasks_total`. Implémentation par **décorateur** `MetricsEventPublisher` : le protocole est inchangé.
- **Prometheus** scrape ; **Grafana** : datasource et dashboard **provisionnés** par fichiers (aucune configuration manuelle).
- **Logs JSON** natifs Spring Boot (`logging.structured.format.console=logstash`) avec **MDC** (`philosopherId`, `lamport`, `msgId`) ⇒ suivre un message de bout en bout.
- Traçage distribué (OpenTelemetry) : **non fait**.

## 6. Pannes
`restart: unless-stopped`, `scripts/chaos.sh` (tue un philosophe/worker au hasard puis le relance). On observe : retransmissions en hausse, attente p95 qui monte, jetons perdus si le mort en détenait (état en mémoire), rééquilibrage Kafka pour un worker.

## 7. Vérifié / non vérifié
Vérifié (`docker run`) : événements via Kafka jusqu'au moniteur (352 repas, Jain 0,9999), métriques, logs JSON avec MDC, job de graphe via topics. Non exécuté : `docker compose`, Kubernetes, CI.
