#!/usr/bin/env bash
# Usage : ./scripts/etape.sh <1|2|3|4|5|7|8|build|logs|down|clean> [variante]
# Équivalent de `make`, pour les machines sans make. Seul Docker est requis.
set -euo pipefail
cd "$(dirname "$0")/.."

declare -A DIRS=( [1]=etape-01-philosophes-gates [2]=etape-02-superviseur-naif [3]=etape-03-section-critique
                  [4]=etape-04-protocole-jetons [5]=etape-05-zookeeper [7]=etape-07-master-worker [8]=etape-08-devops )

compose() { # compose <dossier> <args...> : le fichier .env racine fournit les paramètres
  local dir="$1"; shift
  if docker compose version >/dev/null 2>&1; then
    docker compose --env-file .env -f "$dir/docker-compose.yml" "$@"
  elif command -v docker-compose >/dev/null 2>&1; then
    docker-compose --env-file .env -f "$dir/docker-compose.yml" "$@"
  else
    echo "Docker Compose est requis. Fedora : sudo dnf install docker-compose   (ou plugin docker-compose-plugin)" >&2; exit 1
  fi
}


cmd="${1:?étape ou commande requise}"; variant="${2:-}"
case "$cmd" in
  build) for n in "${!DIRS[@]}"; do [ -f "${DIRS[$n]}/docker-compose.yml" ] && compose "${DIRS[$n]}" build; done ;;
  down|clean)
    for n in "${!DIRS[@]}"; do [ -f "${DIRS[$n]}/docker-compose.yml" ] && compose "${DIRS[$n]}" down -v --remove-orphans || true; done ;;
  logs)
    for n in "${!DIRS[@]}"; do
      if [ -f "${DIRS[$n]}/docker-compose.yml" ] && [ -n "$(compose "${DIRS[$n]}" ps -q 2>/dev/null)" ]; then
        compose "${DIRS[$n]}" logs -f --tail=50; break
      fi
    done ;;
  *)
    dir="${DIRS[$cmd]:?étape inconnue : $cmd}"
    "$0" down >/dev/null 2>&1 || true   # une seule étape à la fois : mêmes ports
    # La variante est transmise par VARIANTE (choisit le profil Spring dans le compose de l'étape)
    if [ "$cmd" = 2 ] && [ "$variant" = interblocage ]; then
      # Réflexion courte + délai entre les deux fourchettes : tous prennent leur gauche, puis attendent leur droite
      export RACE_WINDOW_MS=0 DELAY_BETWEEN_FORKS_MS=1500 THINK_MIN_MS=100 THINK_MAX_MS=400 EAT_MIN_MS=100 EAT_MAX_MS=200
    fi
    VARIANTE="$variant" compose "$dir" up --build -d
    echo; echo "Étape $cmd ${variant:+($variant)} démarrée."
    echo "  Dashboard : http://localhost:8080"
    echo "  Stats     : curl localhost:8080/api/stats"
    echo "  Arrêt     : make down" ;;
esac
