# TP1 : instances d'un service et Docker

Sujet : [sujet-tp1.pdf](../../tps-springboot-avance/tp1-docker/sujet-tp1.pdf). Code : `tps-springboot-avance/tp1-docker/hello-service`.

## Lancer
```bash
make tp1
curl "localhost:8080/hello?name=Alice"    # Hello Alice!
curl "localhost:8081/hello?name=Bob"      # Hello Bob!
make down
```

## Les notions
- **Microservice** : un petit programme autonome qu'on interroge par le réseau.
- **Instance** : un exemplaire en train de tourner. Le même programme peut avoir plusieurs instances.
- **Port** : un numéro de « guichet » sur la machine. Un seul programme peut occuper un guichet.
- **Spring Boot** : un outil Java qui configure le serveur web à notre place.
- **Image et conteneur** : l'image est le modèle figé, le conteneur est l'exemplaire qui tourne.

## Réponses aux questions

### Section 2 : deuxième instance sur le même port
1. **Que se passe-t-il ?** La deuxième instance ne démarre pas et s'arrête.
2. **Message d'erreur :** `Web server failed to start. Port 8080 was already in use.`
3. **Problème :** deux programmes veulent occuper le même port.
4. **Pourquoi ?** Le système d'exploitation n'autorise qu'un seul programme à écouter sur un port. Le premier l'a déjà.

### Section 3 : ports différents
1. **Même code ?** Oui, exactement le même programme ; seul le réglage du port change.
2. **Micro-service ou instance ?** Le micro-service est le programme. Une instance est un exemplaire de ce programme en train de tourner, avec sa propre mémoire et son propre port.
3. **Rôle du port :** il désigne à quelle instance on s'adresse sur la machine.

### Section 5 : avec Docker
1. **Les deux commandes** lancent la même image, reliée à deux ports différents de la machine.
2. **`8080:8080` :** le port 8080 de la machine est relié au port 8080 du conteneur.
3. **`8081:8080` :** le port 8081 de la machine est relié au port 8080 du conteneur.
4. **Pourquoi le même port interne ?** Chaque conteneur a son propre réseau isolé : leurs ports 8080 sont différents.
5. **Port de la machine ou du conteneur :** celui de la machine est utilisé de l'extérieur et doit être unique ; celui du conteneur est celui sur lequel l'application écoute à l'intérieur.

## Les commandes à la main (sections 1 à 5 du sujet)
```bash
cd tps-springboot-avance/tp1-docker/hello-service
mvn spring-boot:run                                                  # Java 17 et Maven requis
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"
docker build -t hello-service .
docker run -p 8080:8080 hello-service
docker run -p 8081:8080 hello-service
```
