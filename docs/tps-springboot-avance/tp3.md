# TP3 : Kafka

Sujet : [sujet-tp3.pdf](../../tps-springboot-avance/tp3-kafka/sujet-tp3.pdf). Code : `tps-springboot-avance/tp3-kafka`.

## Lancer
```bash
make tp3                 # interface Kafka : http://localhost:8090
curl -XPOST localhost:8082/commandes -H 'Content-Type: application/json' \
     -d '{"client_id":2,"produit":"PC","montant":1200}'
curl localhost:8083/clients/stats
curl localhost:8084/stats/produits
curl localhost:8084/stats/ca

make tp3-groupes         # deux lecteurs dans le même groupe
make tp3-philo           # philosophes avec un arbitre
make tp3-philo-distribue # philosophes sans arbitre
make down
```

## Le principe
Au lieu d'appeler directement un autre service, on **dépose un message** dans Kafka. `commandes` publie « une commande a été créée » ; `clients` et `statistiques` la lisent chacun de leur côté. Les services ne se connaissent pas.

## Les notions
| Mot | Sens |
|---|---|
| Topic | un fil de messages qui porte un nom |
| Partition | un topic est découpé en plusieurs files ; l'ordre n'est garanti que dans une file |
| Offset | la position d'un message dans sa file |
| Clé | les messages de même clé vont dans la même file |
| Producteur / consommateur | celui qui écrit / celui qui lit |
| Groupe de consommateurs | des lecteurs qui se partagent le travail |

Kafka **garde** les messages après lecture, et retient jusqu'où chaque groupe a lu.

## Réponses aux questions

### 1.1 et 1.2 : l'architecture
`docker-compose.yml` lance Kafka (et une interface web) : `docker compose -f tps-springboot-avance/tp3-kafka/docker-compose.yml up -d`, puis `docker ps`.

```
utilisateur --POST /commandes--> commandes --publie--> [topic commandes-creees] --> clients        (groupe clients-group)
                                                                              \--> statistiques   (groupe statistiques-group)
```
Aucun service n'en appelle un autre : ils ne connaissent que Kafka.

### 1.3 L'événement
Une commande créée devient un message dans le topic `commandes-creees` :
```json
{"commande_id": 10, "client_id": 2, "produit": "PC", "montant": 1200, "date_commande": "2026-12-07"}
```

### 1.4 Le producteur `commandes`
- **Dépendances** : `spring-boot-starter-web` (API) et `spring-kafka`.
- **Connexion au broker** : propriété `spring.kafka.bootstrap-servers` (`localhost:9092` sur la machine, `kafka:19092` entre conteneurs).
- **Topic** : `commandes-creees`.
- **Message** : le JSON ci-dessus ; la clé est le numéro du client.
- **Envoi** : `POST /commandes` appelle `KafkaTemplate.send` et répond « 202 accepté ».

### 1.5 Le consommateur `clients`
`@KafkaListener` lit chaque commande, affiche le client, le produit et le montant, et compte les commandes par client (`GET /clients/stats`).

### 1.6 Arrêt de `clients`
Les événements produits pendant l'arrêt **ne sont pas perdus** : Kafka les conserve. Au redémarrage, le service reprend là où il s'était arrêté et les reçoit. Ses compteurs, gardés en mémoire, repartent de zéro.
```bash
docker compose -p tp stop clients      # puis créer des commandes
docker compose -p tp start clients
docker compose -p tp logs clients
```

### 1.7 Le service `statistiques`
Il lit le même topic et calcule le nombre de commandes par produit et le chiffre d'affaires par mois. Le champ `date_commande` a été ajouté à l'événement pour connaître le mois.

### 1.8 Les groupes de consommateurs
- **Même groupe (`groupe-A`)** : les messages sont **partagés**, chacun n'est traité que par un des deux consommateurs. Observé : l'un reçoit les clients 1 et 4, l'autre les clients 2 et 3.
- **Groupes différents** : **chaque** groupe reçoit **tous** les messages.
- **Différence** : répartir le travail, ou diffuser l'information à plusieurs services.

### 1.9 Les philosophes avec Kafka
- **Centralisé** : un arbitre lit les demandes dans l'ordre et accorde les deux fourchettes d'un coup. Pas de blocage, mais l'arbitre est indispensable.
- **Distribué** : chaque philosophe gère la file d'attente de sa fourchette ; chacun prend d'abord le plus petit numéro. Pas de blocage, pas de famine. Le démarrage attend 15 secondes, le temps que Kafka répartisse les files.
