# Comprendre Kafka en détail

## 1. Qu'est-ce que Kafka ?
Apache Kafka est une plateforme de **streaming d'événements** : un **journal distribué, ordonné, persistant et
répliqué** (*commit log*). Des **producteurs** y ajoutent des événements, des **consommateurs** les relisent à leur rythme.
Kafka ne « pousse » pas des messages à un destinataire précis puis les oublie : il **stocke** les événements, et chaque
consommateur retient jusqu'où il a lu.

## 2. Vocabulaire
| Terme | Rôle |
|---|---|
| **Broker** | Serveur Kafka. Un cluster = plusieurs brokers (ici : 1 dans Docker). |
| **Topic** | Catégorie/flux nommé d'événements (`commandes-creees`). |
| **Partition** | Un topic est découpé en partitions : chacune est un journal **ordonné, en ajout seul**. Unité de parallélisme. |
| **Offset** | Numéro séquentiel d'un message dans **sa partition** (0, 1, 2…). L'ordre n'est garanti qu'au sein d'une partition. |
| **Record** | Un message : clé (optionnelle), valeur, timestamp, en-têtes. |
| **Producer** | Publie des records dans un topic. |
| **Consumer** | Lit des records d'un topic. |
| **Consumer group** | Ensemble de consommateurs partageant un `group.id` et se répartissant les partitions. |
| **Replication** | Chaque partition a un *leader* et des *followers* sur d'autres brokers (tolérance aux pannes). |
| **KRaft** | Mode où Kafka gère lui-même ses métadonnées (remplace ZooKeeper, supprimé dans Kafka 4). |

## 3. Le chemin d'un message
1. `kafkaTemplate.send("commandes-creees", "2", commande)`.
2. Le producteur **sérialise** la valeur (JSON) et la clé (String).
3. **Choix de la partition** : `hash(clé) % nbPartitions`. Même clé ⇒ même partition ⇒ ordre conservé pour cette clé
   (ici : toutes les commandes d'un client). Sans clé : répartition en round-robin « collant ».
4. Le **leader** de la partition ajoute le record à la fin de son journal sur disque (offset suivant).
5. Les followers répliquent. Avec `acks=all`, le producteur n'a sa confirmation qu'une fois les réplicas synchronisés
   (`acks=0` : aucune garantie, `acks=1` : leader seul).
6. Le consommateur fait des `poll()` : il demande « donne-moi les messages à partir de l'offset X ».
7. Après traitement, il **commit** son offset dans le topic interne `__consumer_offsets`, **par groupe et par partition**.

## 4. Kafka n'est pas une file classique
- Dans RabbitMQ/ActiveMQ, un message **disparaît** une fois consommé. Dans Kafka, il **reste** pendant la durée de
  rétention (7 jours par défaut, ou illimitée, ou par taille), qu'il ait été lu ou non.
- Lire ne supprime rien : plusieurs groupes peuvent lire le même topic **indépendamment**, chacun avec ses offsets.
- On peut **rejouer** l'historique (nouveau groupe + `auto-offset-reset=earliest`, ou repositionnement d'offset).
  C'est ce qu'on observe à la question 1.6.

## 5. Groupes de consommateurs (question 1.8)
Règle : **chaque partition est lue par un seul consommateur d'un groupe à la fois.**
- *Même groupe* : les partitions sont réparties. 3 partitions et 2 consommateurs → ex. 2 + 1. Chaque message est traité
  **une seule fois par le groupe** ⇒ **répartition de charge** (comportement « file de travail »).
- *Groupes différents* : chaque groupe reçoit **tous** les messages ⇒ **publication/abonnement**.
- Plus de consommateurs que de partitions dans un groupe ⇒ les surnuméraires restent inactifs. Le nombre de partitions
  borne donc le parallélisme.
- Quand un consommateur arrive ou tombe, Kafka lance un **rebalance** (réaffectation des partitions).
- Le **lag** d'un groupe = (dernier offset du topic) − (offset commité) : indicateur clé de santé.

## 6. Garanties de livraison
- **At-most-once** : on commit avant de traiter ; un crash perd le message.
- **At-least-once** (**défaut de Spring Kafka**) : on commit après traitement ; un crash provoque un **retraitement**
  ⇒ il peut y avoir des **doublons**, d'où l'intérêt de consommateurs **idempotents**.
- **Exactly-once** : producteur idempotent + transactions (Kafka Streams ou `transactional.id`), plus coûteux.
- Ordre : garanti **par partition**, pas entre partitions d'un topic.

## 7. Appliqué au TP
- `commandes` ne sait pas qui consomme : **découplage** dans l'espace (pas d'URL du consommateur) et dans le temps
  (le consommateur peut être arrêté).
- `clients` et `statistiques` sont dans deux groupes ⇒ ils reçoivent chacun toutes les commandes.
- Clé = `client_id` ⇒ ordre des commandes d'un client garanti.
- `auto-offset-reset: earliest` : un groupe **sans offset commité** lit depuis le début (sinon `latest` : seulement
  les nouveaux messages). Cette option ne joue **que** lors de la première connexion d'un groupe.

## 8. REST synchrone vs Kafka asynchrone
| | REST (TP Resilience4j) | Kafka |
|---|---|---|
| Couplage | fort (URL, disponibilité) | faible (via le topic) |
| Panne du destinataire | l'appel échoue ⇒ Retry/CB/Fallback | messages conservés, rattrapage |
| Réponse | immédiate | aucune (il faut un autre événement) |
| Plusieurs destinataires | N appels | N groupes, 1 seule publication |
| Complexité | simple | infrastructure + cohérence éventuelle |

Compromis : un résultat **à terme** (cohérence éventuelle) au lieu d'une réponse immédiate.

## 9. Configuration clés vues dans les fichiers
- `docker-compose.yml` : listeners `HOST` (9092, pour vos services lancés sur la machine) et `INTERNAL` (19092,
  conteneur-à-conteneur). `advertised.listeners` = adresse que le broker **annonce** aux clients : piège classique
  (un client qui reçoit `localhost` depuis l'intérieur d'un conteneur ne retrouve pas le broker).
- `spring.kafka.producer.acks=all`, `JsonSerializer`, `spring.json.add.type.headers=false`.
- Consommateur : `ErrorHandlingDeserializer` (un message JSON invalide ne bloque pas la partition),
  `spring.json.value.default.type`, `spring.json.trusted.packages`.
- `NewTopic` : création déclarative des topics (partitions, réplicas).

## 10. Commandes utiles (dans le conteneur)
```
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
docker exec -it kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic commandes-creees
docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic commandes-creees --from-beginning
docker exec -it kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group clients-group
```
