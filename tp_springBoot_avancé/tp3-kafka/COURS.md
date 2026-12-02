# TP3 — Kafka et Spring Boot (communication asynchrone par événements)

**Sujet** : `sujet-tp3.pdf`. Compléments : `KAFKA.md` (cours détaillé). **Code** : `docker-compose.yml` (Kafka KRaft + kafka-ui), `commandes/` (producteur, 8082), `clients/` (consommateur, 8083), `statistiques/` (2e consommateur, 8084), `philosophes-centralise/` (arbitre Kafka), `philosophes-distribue/` (sans arbitre).

## Lancer
```bash
make tp3          # Kafka + kafka-ui (http://localhost:8090) + commandes + clients + statistiques
curl -XPOST localhost:8082/commandes -H 'Content-Type: application/json' -d '{"client_id":2,"produit":"PC","montant":1200}'
curl localhost:8083/clients/stats          # {"2":1}   commandes par client
curl localhost:8084/stats/produits         # {"PC":1}
curl localhost:8084/stats/ca               # {"2026-12":1200.0}
make tp3-groupes  # 1.8 : deux consommateurs dans le même groupe
make tp3-philo    # 1.9 : philosophes centralisés via Kafka
make tp3-philo-distribue   # 1.9 : philosophes distribués via Kafka
make down
```
`docker compose up -d` (avec `docker-compose.yml`) lance seulement l'infrastructure Kafka comme demandé au §1.1 ; `make tp3` fait la même chose avec `docker run` (pas besoin du plugin compose).

## Architecture (§1.2)
```
POST /commandes ─► commandes ──publie──► [topic commandes-creees] ──► clients (groupe clients-group)
                                                  │
                                                  └────────────────► statistiques (groupe statistiques-group)
```
Aucun appel REST entre services : ils ne se connaissent pas, ils connaissent seulement le topic.

## Concepts (détail dans KAFKA.md)
- **Événement** : fait passé immuable (`CommandeCreee`). **Producteur** publie, **consommateur** lit.
- **Topic / partition / offset** : un topic est découpé en partitions (journaux ordonnés) ; l'offset est la position d'un message dans sa partition. **Ordre garanti seulement par partition.**
- **Clé** : ici `client_id` ⇒ même partition ⇒ les commandes d'un client restent ordonnées.
- **Groupe de consommateurs** : chaque partition est lue par **un seul** consommateur d'un groupe. Même groupe = **répartition de charge** ; groupes différents = **diffusion** (chacun reçoit tout).
- **Offset commité** par groupe : permet de reprendre après arrêt. `auto-offset-reset: earliest` : un groupe nouveau lit depuis le début.
- **Livraison** : par défaut *au moins une fois* (commit après traitement) ⇒ doublons possibles ⇒ consommateurs idempotents.
- **KRaft** : Kafka sans ZooKeeper. `advertised.listeners` : adresse annoncée aux clients (`localhost:9092` pour l'hôte, `kafka:19092` entre conteneurs).
- **Spring Kafka** : `KafkaTemplate.send(topic, clé, valeur)`, `@KafkaListener(topics, groupId)`, `JsonSerializer`/`JsonDeserializer`, `ErrorHandlingDeserializer` (un message illisible ne bloque pas la partition), `NewTopic` (création déclarative), `acks=all` (le producteur attend la réplication).

## Réponses
- **1.4 Producteur** : dépendance `spring-kafka` ; `bootstrap-servers` (connexion au broker) ; topic `commandes-creees` ; JSON `{"commande_id","client_id","produit","montant","date_commande"}` ; `POST /commandes` répond **202 Accepted** (traitement asynchrone).
- **1.5 Consommateur** : `@KafkaListener` affiche client (nom), produit, montant et tient le compteur de commandes par client (`GET /clients/stats`).
- **1.6 Arrêt de `clients`** : les événements **ne sont pas perdus** : Kafka les conserve ; au redémarrage le groupe reprend à son dernier offset commité et reçoit les commandes créées pendant l'arrêt. (Les compteurs sont en mémoire : après redémarrage ils ne comptent que les événements rattrapés — d'où `{"2":1}` dans notre test.) *Test* : `docker stop clients`, créer une commande, `docker start clients`, `docker logs clients`.
- **1.7 Deuxième consommateur** `statistiques` : commandes par produit et chiffre d'affaires par mois. L'événement porte `date_commande` (ajoutée) pour calculer le mois.
- **1.8 Groupes** : `make tp3-groupes` lance `clients-A1` et `clients-A2` (même `groupe-A`) : les 3 partitions sont réparties, chaque message est traité par **un seul** des deux (observé : A1 reçoit les clients 1 et 4, A2 les clients 2 et 3, car la clé détermine la partition). Deux groupes différents (`clients-group`, `statistiques-group`) : **chacun reçoit tous** les messages. Différence : répartition de charge (même groupe) vs publication/abonnement (groupes différents).

## 1.9 Philosophes avec Kafka
**Centralisé** (`philosophes-centralise`) : un **arbitre** (consommateur de `philo-demandes`, topic à 1 partition ⇒ ordre total) accorde les deux fourchettes d'un coup et répond sur `philo-autorisations`. Pas d'interblocage (tout-ou-rien), mais l'arbitre est un point unique.
**Distribué** (`philosophes-distribue`, 5 conteneurs) : chaque philosophe **possède sa fourchette** et gère une file FIFO ; les demandes `REQUEST/RELEASE` passent par `fourchettes-demandes-<run>` (clé = numéro de fourchette), les réponses `GRANT` par `fourchettes-reponses-<run>`. **Chaque philosophe a son propre groupe** pour recevoir tous les messages et filtre les siens. Ordre croissant d'acquisition ⇒ pas d'interblocage ; FIFO ⇒ pas de famine. `RUN_ID` dans le nom des topics évite de rejouer d'anciens messages.
