#!/usr/bin/env bash
# Benchmark de l'étape 7 : CSV puis graphiques PNG (matplotlib dans un conteneur). Seul Docker est requis.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=etape-07-master-worker/bench
mkdir -p "$OUT" .m2-bench
docker run --rm -v "$PWD":/src:Z -v "$PWD/.m2-bench":/root/.m2:Z -w /src maven:3-eclipse-temurin-25 sh -c '
  mvn -q -B -DskipTests install -pl etape-07-master-worker/graph-compute -am &&
  cd etape-07-master-worker/graph-compute &&
  mvn -q -B test-compile dependency:build-classpath -Dmdep.outputFile=/tmp/cp.txt -Dmdep.includeScope=test &&
  java -Xmx3g -cp target/classes:target/test-classes:$(cat /tmp/cp.txt) fr.projet.philo.etape7.Benchmark /src/'"$OUT"'/results.csv'
docker run --rm -v "$PWD/$OUT":/b:Z python:3.12-slim sh -c \
  "pip install -q pandas matplotlib >/dev/null 2>&1 && python /b/plot.py /b/results.csv /b"
echo "CSV et graphiques dans $OUT"
