# Threads virtuels (Java 21 à 25)

## Définition
Threads gérés par la JVM, très légers, montés sur un petit nombre de threads porteurs.

## Intuition
Un handler qui attend (HTTP, verrou) ne monopolise plus un thread de l'OS.

## Dans notre projet
`spring.threads.virtual.enabled=true`, `Thread.ofVirtual()` dans les runners, `Executors.newVirtualThreadPerTaskExecutor()` dans les transports.

## Fonctionnement interne (grandes lignes)
Quand un thread virtuel bloque, il est démonté de son porteur. Java 24 (JEP 491) : synchronized n'épingle plus le porteur.

## Alternatives
Pools de threads classiques, programmation réactive.

## Limites
Ne rendent pas le code thread-safe ; le calcul pur CPU n'y gagne rien.

## Auto-évaluation
1. Que change JEP 491 ?
2. Pourquoi les courses ne disparaissent-elles pas ?
3. Quand ne pas utiliser de threads virtuels ?
