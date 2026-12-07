# Étape 6 : déploiement et supervision (DevOps)

## Le but
Livrer le projet comme on le ferait en entreprise : conteneurs, messagerie, orchestration, automatisation et surveillance.

## Lancer
```bash
make etape6
```
- Tableau de bord : http://localhost:8080
- Grafana (courbes) : http://localhost:3000
- Prometheus (mesures) : http://localhost:9090
- Master du calcul (philosophe 0) : http://localhost:8081

## Sans make, avec Docker seulement
```bash
docker compose -f etape-6-devops/docker-compose.yml up --build
docker compose -p diner down      # tout arrêter
```

## Les outils, en clair
| Outil | À quoi il sert ici |
|---|---|
| **Docker** | emballer chaque service avec tout ce qu'il lui faut |
| **Docker Compose** | démarrer tous les conteneurs ensemble |
| **Kafka** | une boîte aux lettres durable : les services y déposent des messages, d'autres les lisent quand ils veulent |
| **Kubernetes** | lancer, surveiller et redémarrer les conteneurs sur un cluster |
| **GitHub Actions** | compiler et tester automatiquement à chaque envoi de code |
| **Prometheus et Grafana** | collecter des mesures et les afficher |

## Nos choix
- **Un seul `Dockerfile`** pour tous les services : ils se construisent de la même façon. L'image finale ne contient que le nécessaire et ne tourne pas en administrateur.
- **Le protocole des jetons reste en HTTP** (demandé par le sujet, avec une réponse immédiate). Kafka transporte les événements vers le moniteur et les tâches du calcul : si le moniteur est arrêté, rien n'est perdu.
- **Kafka sans ZooKeeper** (mode KRaft), un serveur de moins.
- **Clé des messages = numéro du philosophe** : Kafka garde l'ordre des messages d'une même clé.
- **Un message peut être lu deux fois** : les résultats en double sont donc ignorés.
- **StatefulSet sur Kubernetes** : chaque philosophe garde un nom fixe (`philosopher-0`…), nécessaire pour savoir à qui parler.
- **Journaux au format JSON** avec le numéro du philosophe et du message, pour suivre un message de bout en bout.

## Ce qu'on mesure
Nombre de repas, temps d'attente, messages envoyés et reçus, renvois, tâches de calcul. Le tableau Grafana est configuré automatiquement.

## Limites
- Le déploiement Kubernetes a été testé sur un cluster local (kind), avec la variante de développement ; la variante de production n'a pas été déployée.
- Un seul serveur Kafka, pas de chiffrement.
- Un philosophe redémarré pose le problème décrit à l'[étape 3.3](etape-3.3.md).

## Où est le code
`etape-6-devops` (compose, `k8s/`, `observabilite/`), `.github/workflows`.
