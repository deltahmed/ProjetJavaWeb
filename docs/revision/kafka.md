# Kafka (KRaft)

## Définition
Journal distribué partitionné et répliqué ; publication/abonnement durable.

## Intuition
Découplage, persistance, rejeu, groupes de consommateurs avec rééquilibrage.

## Dans notre projet
`KafkaEventPublisher`, `KafkaEventConsumer`, `KafkaTaskTransport`, `KafkaWorkerListener` ; topics philosopher-events, graph-tasks, graph-results.

## Fonctionnement interne (grandes lignes)
Clé → partition ; ordre par partition ; commit d'offset après traitement ⇒ au moins une fois.

## Alternatives
RabbitMQ, Pulsar, NATS.

## Limites
Ordre global inexistant ; doublons ⇒ idempotence ; messages volumineux à configurer.

## Auto-évaluation
1. Pourquoi l'ordre n'est-il garanti que par partition ?
2. Que fait un rééquilibrage ?
3. Quand commiter l'offset ?
