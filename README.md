# Le dîner des philosophes en microservices

Projet de Master : du dîner des philosophes « naïf » au protocole distribué, ZooKeeper, Master-Worker, Kafka, Kubernetes. Sujet : `projet.pdf`.

## Prérequis
**Docker seul** (avec Docker Compose). JDK 25 et Maven sont optionnels (`./mvnw`).

## Démarrage rapide
```bash
make build        # images Docker (aucun JDK requis)
make etape4       # lance l'étape 4 (protocole à jetons)
open http://localhost:8080   # dashboard ; make down pour arrêter
```
Sans `make` : `./scripts/etape.sh 4` (Linux/macOS) ou `.\scripts\etape.ps1 4` (Windows).

## Les étapes
| Étape | Ce qu'elle montre | Commande | Tag git |
|---|---|---|---|
| 1 | Philosophes gâtés : tous mangent en même temps ; horloges de Lamport locales | `make etape1` | `etape-1-philosophes-gates` |
| 2 | Superviseur naïf : interblocage, course, famine, 7 failles | `make etape2` / `make demo-interblocage` | `etape-2-superviseur-naif` |
| 3 | Section critique : sans verrou (alerte de sûreté) puis avec verrou, équitable | `make etape3-sans-verrou` / `etape3-avec-verrou` / `etape3-equitable` | `etape-3-section-critique` |
| 4 | **Protocole distribué par jetons**, sans superviseur | `make etape4` | `etape-4-protocole-jetons` |
| 5 | Verrous distribués ZooKeeper (Curator), panne et réélection | `make etape5` | `etape-5-zookeeper` |
| 6 | Campagne de tests : concurrence, WireMock, Toxiproxy, analyse de traces | `make test-integration` | `etape-6-tests` |
| 7 | Master-Worker sur graphe : degrés, BFS, pannes, performances | `make etape7`, `make bench` | `etape-7-master-worker` |
| 8 | DevOps : Kafka KRaft, Prometheus, Grafana, Kubernetes, CI | `make etape8`, `make k8s-up` | `etape-8-devops` |
| 9 | Livrables : rapport, oral, questions | `make slides`, `make rapport` | `etape-9-livrables` |

## Ports
Dashboard 8080 · philosophes 8081–8085 · superviseur 8090 · master 8100, workers 8101+ · ZooKeeper 2181–2183 · Kafka 9092 · Prometheus 9090 · Grafana 3000.

## Tests
`make test` (unitaires) · `make test-integration` (tout, `-Pintegration`) · `make test-docker` (dans un conteneur Maven) · `make verifier` (clone propre + chaque étape + smoke tests).

## Dépannage
- **Port occupé** : `make down`, puis `docker ps` ; une seule étape tourne à la fois (mêmes ports).
- **Mémoire Docker** : l'étape 8 lance ~15 conteneurs ; prévoir 6 Go.
- **Windows** : utiliser `scripts/etape.ps1` ; SELinux (Fedora) : volumes avec `:Z`.
- **Interblocage non observé (étape 2)** : démo probabiliste, attendre ou relancer.
- `docker compose` absent : installer le plugin Compose v2.
