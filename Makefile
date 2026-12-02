# Toutes les commandes de lancement. Seul Docker est requis (JDK et Maven optionnels).
COMPOSE ?= docker compose
ET1 = etape-01-philosophes-gates
ET2 = etape-02-superviseur-naif
ET3 = etape-03-section-critique
ET4 = etape-04-protocole-jetons
ET5 = etape-05-zookeeper
ET7 = etape-07-master-worker
ET8 = etape-08-devops

.PHONY: tp1 tp2 tp2-philo tp2-philo-naif tp2-philo-ordonne tp3 tp3-groupes tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent tp-down bench k8s-up k8s-down slides rapport build etape1 etape2 etape3-sans-verrou etape3-avec-verrou etape3-equitable etape3 etape4 etape5 etape7 etape8 \
        demo-interblocage logs down clean test test-integration test-docker verifier

build:
	./scripts/etape.sh build

etape1: ; ./scripts/etape.sh 1
etape2: ; ./scripts/etape.sh 2
etape3-sans-verrou: ; ./scripts/etape.sh 3 sans-verrou
etape3-avec-verrou: ; ./scripts/etape.sh 3 avec-verrou
etape3-equitable: ; ./scripts/etape.sh 3 avec-verrou-equitable
etape3: etape3-avec-verrou
etape4: ; ./scripts/etape.sh 4
etape5: ; ./scripts/etape.sh 5
etape7: ; ./scripts/etape.sh 7
etape8: ; ./scripts/etape.sh 8
demo-interblocage: ; ./scripts/etape.sh 2 interblocage

logs: ; ./scripts/etape.sh logs
down: ; ./scripts/etape.sh down
clean: ; ./scripts/etape.sh clean

test: ; ./mvnw test
test-integration: ; ./mvnw verify -Pintegration
bench: ; ./scripts/bench.sh
k8s-up: ; ./scripts/k8s.sh up
k8s-down: ; ./scripts/k8s.sh down
slides:
	docker run --rm -v "$(PWD)/docs/oral":/home/marp/app/:Z marpteam/marp-cli slides.md --pdf --pptx --allow-local-files
rapport:
	docker run --rm -v "$(PWD)/docs":/data:Z pandoc/extra rapport.md -o rapport.pdf --pdf-engine=xelatex --toc

test-docker:
	docker run --rm -v "$(PWD)":/src -w /src maven:3-eclipse-temurin-25 mvn -B verify -Pintegration

verifier: ; ./scripts/verifier-tout.sh

# TP Spring Boot avancé (dossier tp_springBoot_avancé) : mêmes commandes depuis la racine
TPDIR = tp_springBoot_avancé
tp1 tp2 tp2-philo tp2-philo-naif tp2-philo-ordonne tp3 tp3-groupes tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent:
	$(MAKE) -C $(TPDIR) $@
tp-down: ; $(MAKE) -C $(TPDIR) down
