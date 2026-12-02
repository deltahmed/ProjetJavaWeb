# TP1 — Instances d'un micro-service Spring Boot et Docker

**Sujet** : `sujet-tp1.pdf`. **Code** : `hello-service/` (contrôleur `/hello?name=`, `Dockerfile`).

## Lancer (Docker seul)
```bash
make tp1            # construit l'image, lance 2 conteneurs : 8080 et 8081
curl "localhost:8080/hello?name=Alice"     # Hello Alice!
curl "localhost:8081/hello?name=Bob"       # Hello Bob!
curl localhost:8080/hello                  # Hello World!
make down
```
Sans Docker (Java 17 + Maven) : `cd hello-service && mvn spring-boot:run` ; 2e instance : `mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"`.

## Concepts
**Micro-service** : petite application autonome qui expose une API (ici HTTP/REST) et se déploie seule. **Instance** : un exemplaire en exécution (un processus ou un conteneur) de ce micro-service. Le micro-service est la *recette* (le code), l'instance est le *plat servi* : on peut en lancer plusieurs pour tenir la charge ou la panne.

**Spring Boot** : framework qui auto-configure une application Java. `@SpringBootApplication` = configuration + scan des composants + auto-configuration ; le starter `spring-boot-starter-web` embarque un serveur **Tomcat**. `@RestController` : les valeurs de retour deviennent le corps de la réponse HTTP. `@GetMapping("/hello")` : associe une URL à une méthode. `@RequestParam(defaultValue="World")` : lit `?name=...` avec une valeur par défaut.

**Port** : un numéro (0–65535) qui identifie un « guichet » d'une machine. Un port ne peut être écouté que par **un** processus à la fois sur une même adresse.

**Docker** : conteneur = processus isolé (système de fichiers, réseau, processus propres) créé à partir d'une **image** (modèle figé). `docker build -t hello-service .` crée l'image ; `docker run` crée un conteneur. **Dockerfile multi-stage** : stage 1 = Maven + JDK compile le jar ; stage 2 = JRE seul copie le jar (image finale petite, sans outils de build).

## Réponses aux questions
**§2 — deuxième instance sur le même port 8080**
1. La deuxième instance **échoue au démarrage**.
2. Message : `Web server failed to start. Port 8080 was already in use.` (`java.net.BindException: Address already in use`).
3. Un seul processus peut écouter un port donné : Tomcat ne peut pas « binder » 8080, déjà pris par la première instance.
4. Le système d'exploitation refuse le second `bind` sur la même adresse/port.

**§3 — ports différents (8080 et 8081)**
1. Oui : exactement le même code (même jar), seul le paramètre `server.port` change.
2. Le micro-service est le programme/la définition ; une instance est une exécution de celui-ci. Plusieurs instances partagent le même code mais ont chacune leur mémoire, leur état et leur port.
3. Le port **identifie** l'instance sur la machine et permet au client de choisir laquelle appeler. (Dans une architecture réelle, un répartiteur de charge ou un registre comme Eureka masque ces ports.)

**§5 — Docker, `-p 8080:8080` et `-p 8081:8080`**
2. `8080:8080` = port **hôte** 8080 → port **conteneur** 8080 : tout ce qui arrive sur le port 8080 de la machine est redirigé vers le 8080 du conteneur.
3. `8081:8080` : port hôte 8081 → port conteneur 8080.
4. Chaque conteneur a **son propre espace réseau** : le « 8080 » interne de l'un n'est pas celui de l'autre ; il n'y a donc pas de conflit.
5. Le port hôte est celui qu'on utilise depuis la machine (et qui doit être unique sur l'hôte) ; le port conteneur est celui sur lequel l'application écoute à l'intérieur. `-p hôte:conteneur` fait la correspondance (NAT).

## Commandes du sujet à connaître
`docker build -t hello-service .` · `docker images` · `docker run -p 8080:8080 hello-service` · `docker ps` · `docker logs <nom>` · `docker stop <nom>`.
