#!/usr/bin/env bash
# Lance le monitor (port 8080) et N philosophes (ports 8081..8080+N). Ctrl+C arrête tout.
# Usage : scripts/run-etape1.sh [N]   (défaut 5)
set -euo pipefail
N="${1:-5}"
cd "$(dirname "$0")/.."
mvn -q -DskipTests package
mkdir -p logs
pids=()
trap 'kill "${pids[@]}" 2>/dev/null || true' EXIT INT TERM

java -jar monitor-service/target/monitor-service-*.jar > logs/monitor.log 2>&1 &
pids+=($!)
sleep 4
for i in $(seq 1 "$N"); do
  java -jar philosopher-service/target/philosopher-service-*.jar \
    --philosopher.id="$i" --server.port=$((8080 + i)) > "logs/philosopher-$i.log" 2>&1 &
  pids+=($!)
done
echo "Tableau de bord : http://localhost:8080   (Ctrl+C pour arrêter)"
wait
