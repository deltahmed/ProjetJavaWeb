# Kubernetes

## Définition
Orchestrateur de conteneurs : déploiement, découverte, auto-réparation.

## Intuition
StatefulSet + Service headless pour des pairs à identité stable.

## Dans notre projet
`etape-08-devops/k8s` (Kustomize base + overlays), probes, PDB, ConfigMap/Secret.

## Fonctionnement interne (grandes lignes)
Boucle de réconciliation ; DNS philosopher-N.philosopher ; kind pour un cluster local.

## Alternatives
Nomad, Docker Swarm.

## Limites
Non exécuté dans l'environnement de génération (kind/kubectl absents).

## Auto-évaluation
1. Pourquoi un StatefulSet ?
2. Liveness vs readiness ?
3. À quoi sert un PDB ?
