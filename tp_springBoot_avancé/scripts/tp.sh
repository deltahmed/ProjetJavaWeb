#!/usr/bin/env bash
# Lanceur unique des TP. Seul Docker est requis (pas de Java/Maven/compose sur la machine).
# Usage : ./scripts/tp.sh <commande>      (ou : make <commande>)
set -euo pipefail
cd "$(dirname "$0")/.."
NET=tpnet
KAFKA_IMAGE=apache/kafka:3.8.0

build() { # build <nom-image> <dossier-module>   (compile dans Docker)
  echo ">> construction de l'image $1 (la 1re fois : quelques minutes)"
  DOCKER_BUILDKIT=1 docker build -q -f Dockerfile.tp --build-arg MODULE="$2" -t "$1" . >/dev/null
}
net() { docker network inspect $NET >/dev/null 2>&1 || docker network create $NET >/dev/null; }
run() { # run <nom> <image> [options docker...]   (nom = nom DNS dans le reseau)
  local name="$1" image="$2"; shift 2
  docker rm -f "$name" >/dev/null 2>&1 || true
  docker run -d --name "$name" --network $NET --network-alias "$name" "$@" "$image" >/dev/null
}
wait_http() { # wait_http <url>
  for _ in $(seq 1 90); do curl -fs -o /dev/null "$1" && return 0; sleep 1; done
  echo "!! $1 ne repond pas (voir: docker logs <conteneur>)"; return 1
}
kafka_up() {
  net
  if ! docker ps --format '{{.Names}}' | grep -qx kafka; then
    docker rm -f kafka kafka-ui >/dev/null 2>&1 || true
    # Meme configuration que tp3-kafka/docker-compose.yml (mode KRaft, 3 listeners)
    docker run -d --name kafka --network $NET --network-alias kafka -p 9092:9092 \
      -e KAFKA_NODE_ID=1 -e KAFKA_PROCESS_ROLES=broker,controller \
      -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@kafka:9093 -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER \
      -e KAFKA_LISTENERS=HOST://:9092,INTERNAL://:19092,CONTROLLER://:9093 \
      -e KAFKA_ADVERTISED_LISTENERS=HOST://localhost:9092,INTERNAL://kafka:19092 \
      -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=HOST:PLAINTEXT,INTERNAL:PLAINTEXT,CONTROLLER:PLAINTEXT \
      -e KAFKA_INTER_BROKER_LISTENER_NAME=INTERNAL -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 \
      -e KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1 -e KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1 \
      -e KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS=0 -e KAFKA_NUM_PARTITIONS=3 $KAFKA_IMAGE >/dev/null
    docker run -d --name kafka-ui --network $NET -p 8090:8080 \
      -e KAFKA_CLUSTERS_0_NAME=tp-kafka -e KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS=kafka:19092 \
      provectuslabs/kafka-ui:latest >/dev/null 2>&1 || echo "(kafka-ui indisponible : sans importance)"
  fi
  echo ">> attente de Kafka"
  for _ in $(seq 1 60); do
    docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list >/dev/null 2>&1 && return 0; sleep 1
  done; echo "!! Kafka ne demarre pas"; return 1
}

case "${1:-aide}" in
  # ------------------------------------------------------------------ TP1
  tp1)
    docker build -q -t hello-service tp1-docker/hello-service >/dev/null
    docker rm -f hello-1 hello-2 >/dev/null 2>&1 || true
    docker run -d --name hello-1 -p 8080:8080 hello-service >/dev/null     # 8080:8080 = port hote : port conteneur
    docker run -d --name hello-2 -p 8081:8080 hello-service >/dev/null     # meme port interne 8080, autre port hote
    wait_http "http://localhost:8080/hello" && wait_http "http://localhost:8081/hello"
    echo "OK : instance 1 -> http://localhost:8080/hello?name=Alice | instance 2 -> http://localhost:8081/hello?name=Bob"
    curl -s "localhost:8080/hello?name=Alice"; echo; curl -s "localhost:8081/hello?name=Bob"; echo ;;
  # ------------------------------------------------------------------ TP2
  tp2)
    net; build tp-produit tp2-rest/produit-service; build tp-client tp2-rest/client-service
    run produit-service tp-produit -p 8080:8080
    run client-service tp-client -p 8081:8081 -e PRODUIT_URL=http://produit-service:8080
    wait_http http://localhost:8080/produits/1; wait_http http://localhost:8081/client/produit/1
    echo "OK. Essayez :"
    echo "  curl localhost:8080/produits/1"
    echo "  curl localhost:8081/client/produit/1"
    echo "  curl -XPOST localhost:8080/produits -H 'Content-Type: application/json' -d '{\"id\":4,\"nom\":\"Telephone\",\"prix\":800}'"
    echo "  docker stop produit-service ; curl -i localhost:8081/client/produit/1     # question : que se passe-t-il ?" ;;
  tp2-philo)   # partie 2 : superviseur + 5 philosophes (REST)
    net; build tp-superviseur tp2-rest/superviseur-service; build tp-philosophe tp2-rest/philosophe-service
    run superviseur tp-superviseur -p 8080:8080
    wait_http http://localhost:8080/ordre
    for i in 0 1 2 3 4; do run philosophe-$i tp-philosophe -e PHILO_ID=$i -e SUPERVISEUR_URL=http://superviseur:8080; done
    sleep 15; echo "---- journal du superviseur ----"; docker logs superviseur 2>&1 | grep -E "SERVI|termine|TOUS"
    echo "---- console d'un philosophe ----"; docker logs philosophe-0 2>&1 | grep "Philosophe" ;;
  tp2-philo-distribue)   # usage : tp2-philo-distribue [naif|ordonne]
    MODE="${2:-ordonne}"; net; build tp-philo-dist tp2-rest/philosophe-distribue
    PAIRS=$(for i in 0 1 2 3 4; do printf "http://philo-$i:8080,"; done | sed 's/,$//')
    for i in 0 1 2 3 4; do run philo-$i tp-philo-dist -e PHILO_ID=$i -e N_PHILOSOPHES=5 -e PAIRS="$PAIRS" -e MODE=$MODE -e PAUSE_MS=1000 -e TIMEOUT_MS=4000; done
    echo ">> mode=$MODE, attente 40 s"; sleep 40
    for i in 0 1 2 3 4; do docker logs philo-$i 2>&1 | grep -E "MANGER|FIN|TIMEOUT" | sed "s/^/[philo-$i] /" | tail -4; done ;;
  # ------------------------------------------------------------------ TP3
  tp3)
    kafka_up
    for m in commandes clients statistiques; do build tp-$m tp3-kafka/$m; done
    B="-e KAFKA_BOOTSTRAP=kafka:19092"
    run commandes tp-commandes -p 8082:8082 $B
    run clients tp-clients -p 8083:8083 $B
    run statistiques tp-statistiques -p 8084:8084 $B
    wait_http http://localhost:8083/clients/stats
    echo "OK (interface Kafka : http://localhost:8090). Essayez :"
    echo "  curl -XPOST localhost:8082/commandes -H 'Content-Type: application/json' -d '{\"client_id\":2,\"produit\":\"PC\",\"montant\":1200}'"
    echo "  curl localhost:8083/clients/stats ; curl localhost:8084/stats/produits ; curl localhost:8084/stats/ca"
    echo "  docker stop clients ; (creer des commandes) ; docker start clients ; docker logs clients   # question 1.6" ;;
  tp3-groupes)  # question 1.8 : 2 consommateurs dans le MEME groupe (repartition) + un groupe different
    kafka_up; build tp-clients tp3-kafka/clients
    for i in 1 2; do run clients-A$i tp-clients -e KAFKA_BOOTSTRAP=kafka:19092 -e GROUP_ID=groupe-A -e SERVER_PORT=808$((4+i)) -p 808$((4+i)):808$((4+i)); done
    echo "clients-A1 et clients-A2 : meme groupe -> chaque message va a UN seul. Observez : docker logs -f clients-A1 / clients-A2" ;;
  tp3-philo)    # philosophes centralises avec Kafka (arbitre)
    kafka_up; build tp-philo-central tp3-kafka/philosophes-centralise
    run philo-central tp-philo-central -e KAFKA_BOOTSTRAP=kafka:19092
    sleep 20; docker logs philo-central 2>&1 | grep -E "PENSE|FAIM|MANGE|Arbitre" | tail -15; echo "(suite : docker logs -f philo-central)" ;;
  tp3-philo-distribue)
    kafka_up; build tp-philo-kdist tp3-kafka/philosophes-distribue
    RUN=$(date +%s)
    for i in 0 1 2 3 4; do run philo-k$i tp-philo-kdist -e PHILO_ID=$i -e RUN_ID=$RUN -e KAFKA_BOOTSTRAP=kafka:19092 -e REPAS=2; done
    echo ">> attente 60 s"; sleep 60
    for i in 0 1 2 3 4; do docker logs philo-k$i 2>&1 | grep -E "MANGE|MANGER|FIN|TIMEOUT" | sed "s/^/[philo-k$i] /" | tail -3; done ;;
  # ------------------------------------------------------------------ TP4
  tp4)
    net; build tp-eureka-service tp4-eureka/eureka-service; build tp-eureka-client tp4-eureka/eureka-client
    run eureka-service tp-eureka-service -p 8761:8761
    wait_http http://localhost:8761/
    for p in 8080 8081; do
      run client-$p tp-eureka-client -p $p:$p -e SERVER_PORT=$p -e EUREKA_URL=http://eureka-service:8761/eureka/ -e EUREKA_INSTANCE_PREFER_IP_ADDRESS=true
    done
    wait_http http://localhost:8080/service-instances/a-bootiful-client
    echo "OK. Tableau de bord Eureka : http://localhost:8761  (2 instances de A-BOOTIFUL-CLIENT apres ~30 s)"
    echo "  curl localhost:8080/service-instances/a-bootiful-client" ;;
  # ------------------------------------------------------------------ TP5
  tp5)
    net; build tp-service-client tp5-resilience4j/service-client; build tp-service-commande tp5-resilience4j/service-commande
    run service-client tp-service-client -p 8081:8081
    run service-commande tp-service-commande -p 8080:8080 -e CLIENT_URL=http://service-client:8081
    wait_http http://localhost:8080/commandes/10
    echo "OK. Scenarios :"
    echo "  curl localhost:8080/commandes/10                       # normal"
    echo "  docker stop service-client ; curl localhost:8080/commandes/10   # panne -> retry puis fallback"
    echo "  for i in 1 2 3 4 5 6; do curl -s localhost:8080/commandes/10; echo; done ; curl localhost:8080/actuator/circuitbreakers   # circuit OPEN"
    echo "  docker start service-client                            # HALF_OPEN puis CLOSED apres 10 s"
    echo "  make tp5-lent                                          # service client lent (10 s) -> TimeLimiter" ;;
  tp5-lent)
    net; build tp-service-client tp5-resilience4j/service-client
    run service-client tp-service-client -p 8081:8081 -e CLIENT_DELAY_MS=10000
    echo "service-client ralenti a 10 s. curl -w '%{time_total}s\n' localhost:8080/commandes/10  (TimeLimiter 2 s x 3 tentatives + attentes = ~8 s puis fallback)" ;;
  # ------------------------------------------------------------------ nettoyage
  down)
    docker ps -aq --filter "network=$NET" | xargs -r docker rm -f >/dev/null
    docker rm -f hello-1 hello-2 kafka kafka-ui >/dev/null 2>&1 || true
    docker network rm $NET >/dev/null 2>&1 || true
    echo "tout est arrete" ;;
  *) echo "commandes : tp1 tp2 tp2-philo tp2-philo-distribue [naif|ordonne] tp3 tp3-groupes tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent down" ;;
esac
