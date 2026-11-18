#!/usr/bin/env bash
# Lance une version du projet. Ctrl+C arrête tout.
# Usage : scripts/demo.sh <mode> [N]        (N = nombre de philosophes, défaut 5)
#   gates         étape 1   philosophes gâtés + moniteur
#   naive         étape 2   superviseur naïf (interblocage visible)
#   pair-unsafe   étape 3.1 paire sans verrou (course)
#   pair-locked   étape 3.2 paire avec verrou
#   token         étape 4   protocole distribué par jetons (sans superviseur)
set -euo pipefail
MODE="${1:?mode requis : gates|naive|pair-unsafe|pair-locked|token}"
N="${2:-5}"
cd "$(dirname "$0")/.."
mvn -q -DskipTests package 2>/dev/null
mkdir -p logs
pids=()
trap 'kill "${pids[@]}" 2>/dev/null || true' EXIT INT TERM

start() { # nom, commande...
  local name="$1"; shift
  "$@" > "logs/$name.log" 2>&1 &
  pids+=($!)
}

start monitor java -jar monitor-service/target/monitor-service-*.jar

SUP_PROFILE=""
case "$MODE" in
  gates)       PHIL_PROFILE="" ;;
  naive)       SUP_PROFILE=naive;  PHIL_PROFILE="supervisor-naive" ;;
  pair-unsafe) SUP_PROFILE=naive;  PHIL_PROFILE="supervisor-pair" ;;
  pair-locked) SUP_PROFILE=locked; PHIL_PROFILE="supervisor-pair" ;;
  token)       PHIL_PROFILE="token" ;;
  *) echo "mode inconnu : $MODE"; exit 1 ;;
esac

if [ -n "$SUP_PROFILE" ]; then
  start supervisor java -jar supervisor-service/target/supervisor-service-*.jar \
    --spring.profiles.active="$SUP_PROFILE" --supervisor.forks="$N" --supervisor.race-window-ms=20
fi
sleep 4

PEERS=$(for i in $(seq 0 $((N - 1))); do printf "http://localhost:%d," $((8081 + i)); done)
PEERS="${PEERS%,}"
for i in $(seq 0 $((N - 1))); do
  start "philosopher-$i" java -jar philosopher-service/target/philosopher-service-*.jar \
    ${PHIL_PROFILE:+--spring.profiles.active=$PHIL_PROFILE} \
    --philosopher.id="$i" --philosopher.total="$N" --server.port=$((8081 + i)) \
    --philosopher.peers="$PEERS"
done
echo "[$MODE] tableau de bord : http://localhost:8080   (Ctrl+C pour arrêter)"
wait
