#!/usr/bin/env bash
# make k8s-up / k8s-down : cluster kind, chargement des images, déploiement Kustomize, port-forward du dashboard.
# Prérequis : docker, kind, kubectl (non vérifié dans l'environnement de génération : ces outils n'y étaient pas installés).
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:?up|down}" in
  up)
    kind get clusters | grep -qx diner || kind create cluster --name diner
    docker build --build-arg MODULE=commun/monitor-service -t diner-monitor:ci .
    docker build --build-arg MODULE=etape-08-devops/philosopher-service -t diner-philosopher:ci .
    kind load docker-image diner-monitor:ci diner-philosopher:ci --name diner
    kubectl apply -k etape-08-devops/k8s/overlays/dev
    kubectl -n diner rollout status deploy/monitor --timeout=180s
    kubectl -n diner rollout status statefulset/philosopher --timeout=240s
    echo "Dashboard : http://localhost:8080 (Ctrl+C pour fermer le port-forward)"
    kubectl -n diner port-forward svc/monitor 8080:8080 ;;
  down)
    kind delete cluster --name diner ;;
esac
