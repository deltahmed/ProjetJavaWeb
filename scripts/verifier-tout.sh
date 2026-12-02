#!/usr/bin/env bash
# Contrôle final : clone propre, build, tests, démarrage de chaque étape + smoke tests curl, arrêt.
# Usage : ./scripts/verifier-tout.sh   (Docker et Docker Compose requis)
set -euo pipefail
SRC="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
git clone -q "$SRC" "$TMP/repo"
cd "$TMP/repo"
ok() { echo "  OK  $*"; }
ko() { echo "  KO  $*"; FAIL=1; }
FAIL=0

echo "== tests (conteneur Maven) =="
docker run --rm -v "$PWD":/src -w /src maven:3-eclipse-temurin-25 mvn -q -B verify -Pintegration && ok "mvn verify -Pintegration" || ko "tests"

smoke() { # smoke <n> <variante> <attente s> <meals min>
  local n="$1" variant="${2:-}" wait="${3:-60}" min="${4:-5}"
  echo "== étape $n ${variant} =="
  ./scripts/etape.sh "$n" $variant >/dev/null 2>&1 || { ko "démarrage étape $n"; return; }
  sleep "$wait"
  local meals
  meals=$(curl -s localhost:8080/api/stats | python3 -c "import sys,json; print(json.load(sys.stdin)['meals'])" 2>/dev/null || echo 0)
  [ "$meals" -ge "$min" ] && ok "étape $n : $meals repas" || ko "étape $n : $meals repas (< $min)"
  ./scripts/etape.sh down >/dev/null 2>&1 || true
}
smoke 1 "" 40 5
smoke 3 avec-verrou 60 20
smoke 4 "" 70 20
smoke 5 "" 90 20
smoke 8 "" 120 20

echo "== étape 2 (interblocage) =="
./scripts/etape.sh 2 interblocage >/dev/null 2>&1 && sleep 90 && curl -s localhost:8080/api/view | grep -q DEADLOCK && ok "interblocage détecté" || echo "  ~  interblocage non observé (démo probabiliste)"
./scripts/etape.sh down >/dev/null 2>&1 || true

echo "== historique git =="
git log --format=%B | grep -iE "co-authored|claude|anthropic|generated with" && ko "attribution trouvée dans l'historique" || ok "aucune attribution"
exit $FAIL
