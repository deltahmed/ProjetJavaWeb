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
  * [Construit avec](#construit-avec)
* [Installation et utilisation](#installation-et-utilisation)
  * [Prérequis](#prérequis)
  * [Installation](#installation)
  * [Utilisation](#utilisation)
* [Organisation du dépôt](#organisation-du-dépôt)
* [Travaux pratiques](#travaux-pratiques)
* [Contributeurs](#contributeurs)

## A propos du projet

Des philosophes sont assis autour d'une table. Chacun pense, puis a faim, puis mange. Pour manger il lui faut **deux fourchettes**, et il n'y en a pas assez pour tout le monde en même temps. Derrière cette histoire se cache un vrai problème d'informatique : comment partager des ressources entre plusieurs programmes sans que deux d'entre eux utilisent la même, sans que tout se bloque, et sans que l'un attende pour toujours.

Ici chaque philosophe est un **microservice** : un petit programme indépendant qui communique avec les autres par le réseau. Le projet avance par étapes, de la version la plus naïve à une version distribuée, testée et supervisée. Un tableau de bord web montre en direct qui pense, qui attend et qui mange.

Les numéros d'étape sont ceux des sections du [sujet](projet.pdf).

| Section | Ce qu'on fait | Documentation |
|---|---|---|
| 1 | Des philosophes sans contrainte, et un service qui les observe | [etape-1](docs/etape-1.md) |
| 2 | Un superviseur naïf, et la liste de ses défauts | [etape-2](docs/etape-2.md) |
| 3.1 et 3.2 | La section critique, sans puis avec verrou | [etape-3](docs/etape-3.md) |
| 3.3 | Sans superviseur : les philosophes s'échangent des jetons | [etape-3.3](docs/etape-3.3.md) |
| 3.4 | La même chose avec ZooKeeper, et la comparaison | [etape-3.4](docs/etape-3.4.md) |
| 4 | Les tests | [etape-4](docs/etape-4.md) |
| 5 | Un philosophe Master et des philosophes Workers sur un grand graphe | [etape-5](docs/etape-5.md) |
| 6 | Déploiement et supervision (DevOps) | [etape-6](docs/etape-6.md) |

### Construit avec

![Java](https://img.shields.io/badge/-Java%2025-05122A?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/-Spring%20Boot%204-05122A?style=for-the-badge&logo=springboot)
![Maven](https://img.shields.io/badge/-Maven-05122A?style=for-the-badge&logo=apachemaven)
![Docker](https://img.shields.io/badge/-Docker-05122A?style=for-the-badge&logo=docker)
![ZooKeeper](https://img.shields.io/badge/-ZooKeeper-05122A?style=for-the-badge&logo=apache)
![Kafka](https://img.shields.io/badge/-Kafka-05122A?style=for-the-badge&logo=apachekafka)
![Kubernetes](https://img.shields.io/badge/-Kubernetes-05122A?style=for-the-badge&logo=kubernetes)
![Prometheus](https://img.shields.io/badge/-Prometheus-05122A?style=for-the-badge&logo=prometheus)
![Grafana](https://img.shields.io/badge/-Grafana-05122A?style=for-the-badge&logo=grafana)

## Installation et utilisation

### Prérequis

**Docker avec Docker Compose** suffit. Sur Windows et macOS, Docker Desktop les contient. Sur Fedora : `sudo dnf install docker-compose`. Vérifier avec `docker compose version`.

En option : `make` (raccourcis), Java 25 (tests), kind et kubectl (Kubernetes).

### Installation

Cloner le dépôt et ouvrir un terminal dans son dossier. Il n'y a rien d'autre à installer. Le premier lancement télécharge les dépendances et prend quelques minutes.

### Utilisation

Deux façons au choix, qui font la même chose.

**1. Avec Docker seulement** (Windows, macOS, Linux)

```bash
docker compose -f etape-3.3-protocole-jetons/docker-compose.yml up --build
```
`Ctrl+C` arrête. Avant de passer à une autre étape : `docker compose -p diner down`.

| Étape | Fichier à donner après `-f` |
|---|---|
| 1 | `etape-1-philosophes-gates/docker-compose.yml` |
| 2 | `etape-2-superviseur-naif/docker-compose.yml` (blocage : `.../interblocage.yml`) |
| 3.1 | `etape-3-section-critique/3.1-sans-verrou.yml` |
| 3.2 | `etape-3-section-critique/docker-compose.yml` (équitable : `.../3.2-equitable.yml`) |
| 3.3 | `etape-3.3-protocole-jetons/docker-compose.yml` |
| 3.4 | `etape-3.4-zookeeper/docker-compose.yml` |
| 5 | `etape-5-master-worker/docker-compose.yml` |
| 6 | `etape-6-devops/docker-compose.yml` |

**2. Avec make** (nos raccourcis)

Nous avons choisi de réutiliser nos compétences de préING en écrivant un **Makefile** : une commande courte lance n'importe quelle étape ou n'importe quel TP, et arrête d'abord ce qui tournait.

```bash
make              # la liste des commandes
make etape3.3     # lancer
make down         # tout arrêter
```

**Ouvrir l'application**
+ Tableau de bord : http://localhost:8080
+ Philosophes : http://localhost:8081 à 8085 (le philosophe 0 est le Master aux étapes 5 et 6)
+ Étape 6 : Grafana http://localhost:3000, Prometheus http://localhost:9090

**Les tests (section 4)** : `./mvnw verify -Pintegration` (ou `make test-integration`).

Deux scripts restent dans `scripts/` : `bench.sh` (mesures de la section 5) et `k8s.sh` (Kubernetes de la section 6).

## Organisation du dépôt

```
commun/                 code partagé + tableau de bord (monitor-service)
etape-1 ... etape-6     un dossier par section du sujet, avec ses fichiers Docker Compose
tps-springboot-avance/                    code et sujets des 5 TP Spring Boot
docs/                   une page par étape, et docs/tps-springboot-avance/ : une page par TP
scripts/                mesures de performance et Kubernetes
Makefile                raccourcis
Dockerfile              recette commune pour construire l'image de chaque service
.env                    réglages, utilisables avec : docker compose --env-file .env -f ... up
projet.pdf              le sujet
```

## Travaux pratiques

Mêmes deux façons. Avec Docker seul : `docker compose -f <fichier> up --build`, puis `docker compose -p tp down`.

| TP | make | Fichier (dans `tps-springboot-avance/`) |
|---|---|---|
| [1](docs/tps-springboot-avance/tp1.md) | `tp1` | `tp1-docker/docker-compose.yml` |
| [2](docs/tps-springboot-avance/tp2.md) | `tp2`, `tp2-philo`, `tp2-philo-naif`, `tp2-philo-ordonne` | `tp2-rest/` : `docker-compose.yml`, `philosophes.yml`, `naif.yml`, `philosophes-distribue.yml` |
| [3](docs/tps-springboot-avance/tp3.md) | `tp3`, `tp3-groupes`, `tp3-philo`, `tp3-philo-distribue` | `tp3-kafka/` : `services.yml`, `groupes.yml`, `philosophes.yml`, `philosophes-distribue.yml` |
| [4](docs/tps-springboot-avance/tp4.md) | `tp4` | `tp4-eureka/docker-compose.yml` |
| [5](docs/tps-springboot-avance/tp5.md) | `tp5`, `tp5-lent` | `tp5-resilience4j/` : `docker-compose.yml`, `lent.yml` |

## Contributeurs

<a href="https://github.com/deltahmed/ProjetJavaWeb/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=deltahmed/ProjetJavaWeb" alt="contributeurs" />
</a>
