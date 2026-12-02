# CI/CD (GitHub Actions)

## Définition
Automatiser build, tests, publication, déploiement.

## Intuition
Chaque push est vérifié ; les images sont publiées sur tag.

## Dans notre projet
`.github/workflows/ci.yml`, `docker.yml`, `k8s-smoke.yml`.

## Fonctionnement interne (grandes lignes)
Jobs, matrices, cache Maven, artefacts JaCoCo, GHCR.

## Alternatives
GitLab CI, Jenkins.

## Limites
Workflows non exécutés ici (syntaxe validée seulement).

## Auto-évaluation
1. Pourquoi un cache Maven ?
2. À quoi sert le smoke test ?
3. Que publie docker.yml ?
