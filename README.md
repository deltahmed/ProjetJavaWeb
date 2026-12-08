<h1 align="center">
  🍴 Le dîner des philosophes en microservices 🍴
</h1>

<p align="center">
  <a href="https://github.com/deltahmed/ProjetJavaWeb">
    <img src="https://img.shields.io/github/contributors/deltahmed/ProjetJavaWeb.svg?style=for-the-badge" alt="contributeurs" /></a>
  <a href="https://github.com/deltahmed/ProjetJavaWeb">
    <img src="https://img.shields.io/github/issues/deltahmed/ProjetJavaWeb.svg?style=for-the-badge" alt="issues" /></a>
</p>

## Table des matières

* [A propos du projet](#a-propos-du-projet)
* [Démarrage rapide](#démarrage-rapide)
* [Commandes de lancement raccourcies avec make](#commandes-de-lancement-raccourcies-avec-make)
* [Commandes uniquement avec Docker](#commandes-uniquement-avec-docker)
* [Explications](#explications)
* [Pour aller plus loin](#pour-aller-plus-loin)
* [Organisation du dépôt](#organisation-du-dépôt)
* [Construit avec](#construit-avec)
* [Contributeurs](#contributeurs)

## A propos du projet

Voir [les slides](Slide.pdf) et [le rapport du projet](Rapport.pdf).

Des philosophes sont assis autour d'une table. Chacun pense, puis a faim, puis mange. Pour manger il lui faut **deux fourchettes**, et il n'y en a pas assez pour que tout le monde mange en même temps. Derrière cette histoire se cache un vrai problème d'informatique : comment partager des ressources entre plusieurs programmes sans que deux d'entre eux utilisent la même, sans que tout se bloque, et sans que l'un attende pour toujours.

Ici, chaque philosophe est un **microservice** : un petit programme indépendant qui communique avec les autres par le réseau. Le projet avance par étapes, de la version la plus naïve à une version distribuée, testée et supervisée. Un tableau de bord web montre en direct qui pense, qui attend et qui mange.

## Démarrage rapide

Il faut **Docker**, **Docker Compose** et **make** (Fedora : `sudo dnf install docker docker-compose make`). Il est possible de lancer sans make Docker Suffit

Nous avons choisi de réutiliser nos compétences de préing en écrivant un **Makefile** qui lance tout très facilement.

Lancez une commande, puis ouvrez le tableau de bord : http://localhost:8080

## Commandes de lancement raccourcies avec make

### Projet
- Étape 1 : `make etape1`
- Étape 2 : `make etape2`
- Étape 2, interblocage : `make demo-interblocage`
- Étape 3.1, sans verrou : `make etape3.1`
- Étape 3.2, avec verrou : `make etape3.2`
- Étape 3.2, équitable : `make etape3.2-equitable`
- Étape 3.3, jetons : `make etape3.3`
- Étape 3.4, ZooKeeper : `make etape3.4`
- Étape 5, Master-Worker : `make etape5`
- Étape 6, DevOps : `make etape6`
- Tests (section 4, Java 25) : `make test-integration`
- Tout arrêter : `make down`

### TP Spring Boot avancé
- TP1 : `make tp1`
- TP2, REST : `make tp2`
- TP2, superviseur : `make tp2-philo`
- TP2, naïf : `make tp2-philo-naif`
- TP2, ordonné : `make tp2-philo-ordonne`
- TP3, Kafka : `make tp3`
- TP3, groupes (après TP3 Kafka) : `make tp3-groupes`
- TP3, arbitre : `make tp3-philo`
- TP3, sans arbitre : `make tp3-philo-distribue`
- TP4 : `make tp4`
- TP5 : `make tp5`
- TP5, service lent : `make tp5-lent`
- Tout arrêter : `make down`

## Commandes uniquement avec Docker

### Projet
- Étape 1 : `docker compose -f etape-1-philosophes-gates/docker-compose.yml up --build -d`
- Étape 2 : `docker compose -f etape-2-superviseur-naif/docker-compose.yml up --build -d`
- Étape 2, interblocage : `docker compose -f etape-2-superviseur-naif/interblocage.yml up --build -d`
- Étape 3.1, sans verrou : `docker compose -f etape-3-section-critique/3.1-sans-verrou.yml up --build -d`
- Étape 3.2, avec verrou : `docker compose -f etape-3-section-critique/docker-compose.yml up --build -d`
- Étape 3.2, équitable : `docker compose -f etape-3-section-critique/3.2-equitable.yml up --build -d`
- Étape 3.3, jetons : `docker compose -f etape-3.3-protocole-jetons/docker-compose.yml up --build -d`
- Étape 3.4, ZooKeeper : `docker compose -f etape-3.4-zookeeper/docker-compose.yml up --build -d`
- Étape 5, Master-Worker : `docker compose -f etape-5-master-worker/docker-compose.yml up --build -d`
- Étape 6, DevOps : `docker compose -f etape-6-devops/docker-compose.yml up --build -d`
- Tests (section 4, Java 25) : `./mvnw verify -Pintegration` (Windows : `mvnw.cmd verify -Pintegration`)
- Arrêter (avant de changer d'étape) : `docker compose -p diner down`

### TP Spring Boot avancé
- TP1 : `docker compose -f tps-springboot-avance/tp1-docker/docker-compose.yml up --build -d`
- TP2, REST : `docker compose -f tps-springboot-avance/tp2-rest/docker-compose.yml up --build -d`
- TP2, superviseur : `docker compose -f tps-springboot-avance/tp2-rest/philosophes.yml up --build -d`
- TP2, naïf : `docker compose -f tps-springboot-avance/tp2-rest/naif.yml up --build -d`
- TP2, ordonné : `docker compose -f tps-springboot-avance/tp2-rest/philosophes-distribue.yml up --build -d`
- TP3, Kafka : `docker compose -f tps-springboot-avance/tp3-kafka/services.yml up --build -d`
- TP3, groupes (après TP3 Kafka) : `docker compose -f tps-springboot-avance/tp3-kafka/groupes.yml up --build -d`
- TP3, arbitre : `docker compose -f tps-springboot-avance/tp3-kafka/philosophes.yml up --build -d`
- TP3, sans arbitre : `docker compose -f tps-springboot-avance/tp3-kafka/philosophes-distribue.yml up --build -d`
- TP4 : `docker compose -f tps-springboot-avance/tp4-eureka/docker-compose.yml up --build -d`
- TP5 : `docker compose -f tps-springboot-avance/tp5-resilience4j/docker-compose.yml up --build -d`
- TP5, service lent : `docker compose -f tps-springboot-avance/tp5-resilience4j/lent.yml up --build -d`
- Arrêter (avant de changer de TP) : `docker compose -p tp down`

## Explications

Les numéros d'étape sont ceux du [sujet](projet.pdf).

- Étapes : [1](docs/etape-1.md), [2](docs/etape-2.md), [3.1 et 3.2](docs/etape-3.md), [3.3](docs/etape-3.3.md), [3.4](docs/etape-3.4.md), [4](docs/etape-4.md), [5](docs/etape-5.md), [6](docs/etape-6.md)
- TP : [TP1](docs/tps-springboot-avance/tp1.md), [TP2](docs/tps-springboot-avance/tp2.md), [TP3](docs/tps-springboot-avance/tp3.md), [TP4](docs/tps-springboot-avance/tp4.md), [TP5](docs/tps-springboot-avance/tp5.md)

**Adresses** : tableau de bord http://localhost:8080 · philosophes 8081 à 8085 · Grafana http://localhost:3000 et Prometheus http://localhost:9090 (étape 6)

## Pour aller plus loin

```bash
make bench        # performances de l'étape 5 (Besoin de Java 25)
make k8s-up       # Kubernetes (Besoin de kind et kubernetes-client)
```

## Organisation du dépôt

- `commun/` : code partagé et tableau de bord
- `etape-*/` : un dossier par section du sujet, avec ses fichiers Docker Compose
- `tps-springboot-avance/` : code et sujets des 5 TP
- `docs/` : pages d'explications des étapes et des TP
- `scripts/` : mesures de performance et Kubernetes
- `Makefile` : les raccourcis
- `Dockerfile` : recette commune pour construire l'image de chaque service
- `.env` : les réglages (nombre de philosophes, durées)
- `projet.pdf` : le sujet

## Construit avec

![Java](https://img.shields.io/badge/-Java%2025-05122A?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/-Spring%20Boot%204-05122A?style=for-the-badge&logo=springboot)
![Maven](https://img.shields.io/badge/-Maven-05122A?style=for-the-badge&logo=apachemaven)
![Docker](https://img.shields.io/badge/-Docker-05122A?style=for-the-badge&logo=docker)
![ZooKeeper](https://img.shields.io/badge/-ZooKeeper-05122A?style=for-the-badge&logo=apache)
![Kafka](https://img.shields.io/badge/-Kafka-05122A?style=for-the-badge&logo=apachekafka)
![Kubernetes](https://img.shields.io/badge/-Kubernetes-05122A?style=for-the-badge&logo=kubernetes)
![Prometheus](https://img.shields.io/badge/-Prometheus-05122A?style=for-the-badge&logo=prometheus)
![Grafana](https://img.shields.io/badge/-Grafana-05122A?style=for-the-badge&logo=grafana)

## Contributeurs

<a href="https://github.com/deltahmed/ProjetJavaWeb/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=deltahmed/ProjetJavaWeb" alt="contributeurs" />
</a>
