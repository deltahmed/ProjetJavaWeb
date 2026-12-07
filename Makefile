# Toutes les commandes de lancement du projet et des TP. Seul Docker est requis pour les lancer.
.DEFAULT_GOAL := help
COMPOSE ?= docker compose
STOP = $(COMPOSE) -p diner down -v --remove-orphans >/dev/null 2>&1; $(COMPOSE) -p tp down -v --remove-orphans >/dev/null 2>&1; true
# $(call lancer,fichier) : arrête ce qui tourne puis démarre
lancer = $(STOP); $(COMPOSE) -f $(1) up --build -d

help: ## affiche cette aide
	@grep -hE '^[a-z0-9.-]+:.*## ' $(MAKEFILE_LIST) | awk -F':.*## ' '{printf "  make %-22s %s\n", $$1, $$2}'

##@ Projet
etape1: ## étape 1 : philosophes sans contrainte
	@$(call lancer,etape-1-philosophes-gates/docker-compose.yml)
etape2: ## étape 2 : superviseur naïf
	@$(call lancer,etape-2-superviseur-naif/docker-compose.yml)
demo-interblocage: ## étape 2 réglée pour provoquer l'interblocage
	@$(call lancer,etape-2-superviseur-naif/interblocage.yml)
etape3.1: ## section 3.1 : sans verrou
	@$(call lancer,etape-3-section-critique/3.1-sans-verrou.yml)
etape3.2: ## section 3.2 : avec verrou
	@$(call lancer,etape-3-section-critique/docker-compose.yml)
etape3.2-equitable: ## section 3.2 : verrou et file équitable
	@$(call lancer,etape-3-section-critique/3.2-equitable.yml)
etape3.3: ## section 3.3 : protocole à jetons
	@$(call lancer,etape-3.3-protocole-jetons/docker-compose.yml)
etape3.4: ## section 3.4 : ZooKeeper
	@$(call lancer,etape-3.4-zookeeper/docker-compose.yml)
etape5: ## section 5 : Master-Worker
	@$(call lancer,etape-5-master-worker/docker-compose.yml)
etape6: ## section 6 : DevOps (Kafka, Prometheus, Grafana)
	@$(call lancer,etape-6-devops/docker-compose.yml)
logs: ## journaux de ce qui tourne
	@$(COMPOSE) -p diner logs -f --tail=50
down: ## arrête tout (projet et TP)
	@$(STOP)
test: ## section 4 : tests rapides (JDK 25 requis)
	./mvnw test
test-integration: ## section 4 : tous les tests (JDK 25 + Docker)
	./mvnw verify -Pintegration
bench: ## section 5 : mesures de performance
	@./scripts/bench.sh
k8s-up: ## section 6 : Kubernetes local (kind + kubectl requis)
	@./scripts/k8s.sh up
k8s-down: ## supprime le cluster local
	@./scripts/k8s.sh down

##@ TP
tp1: ## instances et Docker
	@$(call lancer,tps-springboot-avance/tp1-docker/docker-compose.yml)
tp2: ## deux services REST
	@$(call lancer,tps-springboot-avance/tp2-rest/docker-compose.yml)
tp2-philo: ## philosophes avec superviseur
	@$(call lancer,tps-springboot-avance/tp2-rest/philosophes.yml)
tp2-philo-naif: ## philosophes distribués, ordre naïf
	@$(call lancer,tps-springboot-avance/tp2-rest/naif.yml)
tp2-philo-ordonne: ## philosophes distribués, ordonnés
	@$(call lancer,tps-springboot-avance/tp2-rest/philosophes-distribue.yml)
tp3: ## Kafka et ses services
	@$(call lancer,tps-springboot-avance/tp3-kafka/services.yml)
tp3-philo: ## philosophes Kafka centralisés
	@$(call lancer,tps-springboot-avance/tp3-kafka/philosophes.yml)
tp3-philo-distribue: ## philosophes Kafka distribués
	@$(call lancer,tps-springboot-avance/tp3-kafka/philosophes-distribue.yml)
tp4: ## Eureka
	@$(call lancer,tps-springboot-avance/tp4-eureka/docker-compose.yml)
tp5: ## Resilience4j
	@$(call lancer,tps-springboot-avance/tp5-resilience4j/docker-compose.yml)
tp5-lent: ## Resilience4j, service lent
	@$(call lancer,tps-springboot-avance/tp5-resilience4j/lent.yml)
tp3-groupes: ## question 1.8 : deux consommateurs du même groupe (après make tp3)
	@$(COMPOSE) -f tps-springboot-avance/tp3-kafka/groupes.yml up --build -d
tp-down: down
.PHONY: help logs down test test-integration bench k8s-up k8s-down tp-down tp3-groupes etape1 etape2 demo-interblocage etape3.1 etape3.2 etape3.2-equitable etape3.3 etape3.4 etape5 etape6 tp1 tp2 tp2-philo tp2-philo-naif tp2-philo-ordonne tp3 tp3-philo tp3-philo-distribue tp4 tp5 tp5-lent
