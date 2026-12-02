#!/usr/bin/env bash
# Tue un conteneur philosophe ou worker au hasard, attend, puis le redémarre.
# Usage : ./scripts/chaos.sh [secondes d'arrêt, défaut 15]
set -euo pipefail
DOWN="${1:-15}"
victim=$(docker ps --format '{{.Names}}' | grep -E 'philosopher-[0-9]+|worker-[0-9]+' | shuf -n1 || true)
[ -n "$victim" ] || { echo "aucun philosophe/worker en cours d'exécution"; exit 1; }
echo "[chaos] arrêt brutal de $victim pendant ${DOWN}s"
docker kill "$victim" >/dev/null
sleep "$DOWN"
echo "[chaos] redémarrage de $victim"
docker start "$victim" >/dev/null
