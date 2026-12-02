# Docker

## Définition
Conteneurs : processus isolés avec leur système de fichiers.

## Intuition
Reproductibilité : seul Docker est requis pour tout lancer.

## Dans notre projet
`Dockerfile` multi-stage paramétré par MODULE, `docker-compose.yml` par étape, healthchecks.

## Fonctionnement interne (grandes lignes)
Image = couches ; stage de build jeté ; utilisateur non-root ; HEALTHCHECK.

## Alternatives
Podman, buildpacks (Spring Boot build-image), JIB.

## Limites
Compose ≠ orchestrateur de production ; réseau de démo.

## Auto-évaluation
1. Pourquoi multi-stage ?
2. À quoi sert service_healthy ?
3. Pourquoi non-root ?
