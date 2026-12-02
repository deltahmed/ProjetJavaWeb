# TP Spring Boot avancé — code, sujets, concepts, commandes

```
tp_springBoot_avancé/
├── COMMANDES.md            ← COMMENT TOUT LANCER (TP + projet)
├── CONCEPTS-COMMUNS.md     ← Spring Boot, REST, Maven, Docker, styles de communication
├── Makefile, scripts/tp.sh ← lanceurs (Docker seul)
├── tp1-docker/             sujet-tp1.pdf, hello-service/, COURS.md
├── tp2-rest/               sujet-tp2.pdf, produit/client-service, philosophes REST, COURS.md
├── tp3-kafka/              sujet-tp3.pdf, docker-compose.yml, commandes/clients/statistiques/philosophes, KAFKA.md, COURS.md
├── tp4-eureka/             sujet-tp4.pdf, eureka-service, eureka-client, COURS.md
├── tp5-resilience4j/       sujet-tp5.pdf, service-client, service-commande, COURS.md
├── projet-diner-philosophes/   explications détaillées de chaque étape du projet (copie de ProjetJavaWeb/docs/cours)
├── fiche.txt, RAPPORT-ancien.md    notes d'origine
```
Démarrage : `cd ~/Documents/tp_springBoot_avancé && make tp5` puis lire `tp5-resilience4j/COURS.md`.

**Vérifié** (Docker, JDK 17 dans les images) : tp1, tp2 (+philosophes centralisés et distribués naïf/ordonné), tp3 (+groupes, philosophes Kafka), tp4, tp5 (fallback, retry, circuit OPEN puis reprise). `make tp5-lent` aussi (3 tentatives de 2 s + 2 s d attente ≈ 8 s puis fallback).
