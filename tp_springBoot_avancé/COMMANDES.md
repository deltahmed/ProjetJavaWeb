# Comment lancer chaque chose (commandes simples)

## 0. Prérequis
- **Docker** (c'est tout). Pas besoin de Java, Maven ni du plugin Compose pour les **TP**.
- Pour le **projet** (dîner des philosophes) : Docker **Compose v2** est nécessaire. Sur Fedora : `sudo dnf install docker-compose` (ou `docker-compose-plugin`). Test : `docker compose version`.
- La première construction d'une image télécharge Maven et les dépendances (quelques minutes) ; les suivantes utilisent le cache.
- Tout arrêter : `make down` (TP) / `make down` dans le projet.

## 1. Les TP (dossier `tp_springBoot_avancé`)
```bash
cd ~/Documents/tp_springBoot_avancé
make tp1                  # TP1 : 2 instances du hello-service sur 8080 et 8081 (Docker)
make tp2                  # TP2 partie 1 : produit-service (8080) + client-service (8081)
make tp2-philo            # TP2 partie 2 : philosophes REST avec superviseur
make tp2-philo-naif       # TP2 partie 2 : philosophes REST distribués, ordre naïf (interblocage possible)
make tp2-philo-ordonne    # TP2 partie 2 : philosophes REST distribués, ordre des fourchettes
make tp3                  # TP3 : Kafka + kafka-ui (http://localhost:8090) + commandes/clients/statistiques
make tp3-groupes          # TP3 §1.8 : 2 consommateurs dans le même groupe
make tp3-philo            # TP3 §1.9 : philosophes centralisés via Kafka
make tp3-philo-distribue  # TP3 §1.9 : philosophes distribués via Kafka
make tp4                  # TP4 : Eureka (http://localhost:8761) + 2 clients
make tp5                  # TP5 : service-client + service-commande avec Resilience4j
make tp5-lent             # TP5 §8-9 : service client lent (10 s)
make down                 # tout arrêter et nettoyer
```
Chaque dossier `tpN-*/COURS.md` donne les commandes `curl` à essayer, les réponses aux questions et les concepts.
Sans `make` : `./scripts/tp.sh tp3` (même chose).

## 2. Le projet « Le dîner des philosophes en microservices » (dossier `ProjetJavaWeb`)
```bash
cd ~/Documents/ProjetJavaWeb   # racine du dépôt
make etape1                 # philosophes gâtés
make etape2                 # superviseur naïf          |  make demo-interblocage  (provoque l'interblocage)
make etape3-sans-verrou     # course (alerte de sûreté) |  make etape3-avec-verrou  |  make etape3-equitable
make etape4                 # protocole distribué à jetons (le cœur du projet)
make etape5                 # ZooKeeper (Curator)
make etape7                 # Master-Worker sur graphe
make etape8                 # Kafka + Prometheus + Grafana (http://localhost:3000)
make down                   # tout arrêter
make test                   # tests unitaires        |  make test-integration  (tous les tests, via ./mvnw)
make bench                  # benchmark du Master-Worker (CSV + graphiques)
make k8s-up / make k8s-down # Kubernetes (kind + kubectl requis)
```
Dashboard de toutes les étapes : **http://localhost:8080**. Une seule étape tourne à la fois (mêmes ports).

Exemples de manipulations pendant la démo (étape 4) :
```bash
curl localhost:8081/api/state                          # état du philosophe P0
curl -XPOST 'localhost:8082/admin/latency?ms=300'      # ralentit un nœud
curl -XPOST 'localhost:8082/admin/drop-rate?p=0.3'     # perd 30 % des messages entrants
docker compose -f etape-05-zookeeper/docker-compose.yml stop philosopher-3   # panne d'un philosophe (étape 5)
```
Détails des démos : `ProjetJavaWeb/docs/oral/demo.md`.

## 3. Sans Docker (développement)
Java 17+ (TP) / Java 25 (projet) et Maven : dans le dossier d'un service, `mvn spring-boot:run` ; 2e instance : `mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"`. Les TP Kafka nécessitent d'abord `make tp3` pour avoir le broker (port 9092 accessible depuis la machine).

## 4. Dépannage
- *Port déjà utilisé* : `make down`, puis `docker ps` pour voir ce qui tourne.
- *`docker compose` introuvable (projet)* : installer le plugin Compose (voir §0).
- *Une image ne se construit pas* : relancer, la 1re fois dépend du réseau (Maven Central).
- *Voir les logs d'un service* : `docker logs -f <nom>` (ex. `docker logs -f clients`).

## Depuis la racine du dépôt (ProjetJavaWeb)
Le dossier des TP est dans le dépôt : `make tp1` … `make tp5`, `make tp3-philo-distribue`, `make tp-down` fonctionnent aussi depuis la racine (même cibles que ci-dessus ; `make down` y arrête le projet, `make tp-down` les TP).
