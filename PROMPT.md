# MASTER PROMPT — « Le dîner des philosophes en microservices »

Tu vas réaliser **en entier et de façon autonome** mon projet de Master « Le dîner des philosophes en microservices ». Le sujet complet est dans `sujet.pdf` à la racine du dossier. **Lis-le intégralement avant de commencer** : c'est la référence, chaque section (§1 à §8) doit être traitée. Ce document précise *comment* le réaliser. En cas de contradiction, le sujet l'emporte sur ce document.

---

## 0. Mode de travail

- **Tu fais tout, du début à la fin, sans me demander d'accord entre les étapes et sans t'arrêter pour poser des questions.**
- Quand un point du sujet est ambigu, choisis l'interprétation la plus raisonnable et défendable, puis continue. Note chaque choix dans `docs/decisions.md` : le contexte, la décision, les alternatives écartées et pourquoi.
- Tiens à jour en permanence un fichier `PROGRESS.md` à la racine : étapes terminées, étape en cours avec sa sous-tâche, ce qui reste, et les problèmes ouverts. **Si la session est interrompue et que je te dis « continue », relis `PROGRESS.md` et reprends exactement là où tu t'es arrêté.**
- Travaille étape par étape, dans l'ordre de la section 7. **Ne passe jamais à l'étape suivante tant que l'étape courante ne remplit pas sa « Définition de terminé »** : ça compile, les tests passent, la démo Docker démarre, la documentation est écrite, et les commits ainsi que le tag sont faits.
- Vérifie réellement ce que tu affirmes. Lance les builds, les tests et `docker compose up`, et interroge les endpoints avec `curl`. Si un outil n'est pas disponible dans ton environnement (Docker, Kubernetes…), écris quand même la configuration complète et les tests prêts à tourner. Marque-les « non vérifié dans l'environnement de génération » dans `PROGRESS.md` et dans le récapitulatif final, puis continue.
- Ne contourne jamais un test qui échoue en le désactivant ou en affaiblissant ses assertions. Corrige la cause. Seule exception : un test volontairement conçu pour **montrer** une faille (étapes 2 et 3), qui doit être nommé et documenté comme tel.

## 1. Objectif réel et principes

Je serai évalué sur le code, un rapport technique, et surtout **une présentation orale avec des questions de compréhension profonde** sur les concepts (concurrence, exclusion mutuelle distribuée, horloges logiques, interblocage, famine, équité, tolérance aux pannes) et sur les outils (Spring Boot, ZooKeeper, Kafka, Docker, Kubernetes, CI/CD). Je dois pouvoir expliquer et défendre **chaque ligne importante** sans toi. Donc :

- **Simplicité et lisibilité avant tout.** Pas d'astuce, pas d'abstraction inutile, pas de framework superflu. Chaque classe a une responsabilité claire.
- **Code en anglais** (noms de classes, méthodes, variables). **Commentaires, Javadoc des classes clés, documentation, messages de commit et logs métier en français.**
- Commente les **endroits clés** : les sections critiques, les règles du protocole, les invariants, et les raisons des choix de concurrence. Ne commente pas l'évident.
- Énonce explicitement dans le code les **invariants** de sûreté (par exemple « une fourchette a au plus un détenteur »), sous forme de méthode `checkInvariants()` ou d'assertions utilisées par les tests.
- Rends le code **testable et déterministe** : injecte l'horloge physique (`java.time.Clock`), l'aléatoire (`RandomGenerator` avec graine configurable) et l'attente (une interface `Sleeper`). Les tests unitaires n'utilisent jamais de vrai `Thread.sleep`.
- Les étapes doivent être **séparées et visibles** : un dossier par étape, une commande par étape, un tag git par étape et un README par étape. On doit pouvoir montrer l'évolution du naïf vers le distribué en lançant les étapes l'une après l'autre.

## 2. Règles Git (strictes)

1. Initialise le dépôt s'il n'existe pas. Vérifie que `git config user.name` et `git config user.email` sont définis ; s'ils ne le sont pas, arrête-toi et demande-les-moi (c'est la **seule** question autorisée).
2. **Ne t'ajoute jamais comme co-auteur.** Aucune ligne `Co-Authored-By`, aucune mention « Generated with Claude Code », « Claude », « Anthropic » ou « IA » dans les messages de commit, les tags, le code, les commentaires ou la documentation. Les commits utilisent uniquement mon identité git.
   - Vérifie dans ta propre documentation quel réglage désactive l'attribution automatique des commits, et applique-le dans la configuration locale du projet (non versionnée).
   - Installe en plus un hook **non versionné** `.git/hooks/commit-msg` (rends-le exécutable) qui refuse tout message contenant `Co-Authored-By`, `Claude`, `Anthropic` ou `Generated with` (insensible à la casse).
3. **Beaucoup de petits commits atomiques**, au fil de l'eau, en moyenne **8 à 15 commits par étape**, chacun cohérent et compilable : squelette du module, modèle, logique métier, contrôleur, configuration, tests unitaires, tests d'intégration, Docker, dashboard, documentation… **Jamais** un gros commit par étape, **jamais** un commit final unique.
4. Messages en français, à l'impératif, au format Conventional Commits : `type(portée): description`, avec `type` parmi `feat`, `fix`, `test`, `docs`, `refactor`, `chore`, `build`, `ci`, `perf`. Par exemple : `feat(etape-4): diffuser les demandes horodatées aux autres philosophes`. Ajoute un corps de message quand le « pourquoi » n'est pas évident.
5. À la fin de chaque étape, pose un **tag annoté** : `etape-1-philosophes-gates`, `etape-2-superviseur-naif`, `etape-3-section-critique`, `etape-4-protocole-jetons`, `etape-5-zookeeper`, `etape-6-tests`, `etape-7-master-worker`, `etape-8-devops`, `etape-9-livrables`.
6. Ne fais **aucun push** et ne réécris jamais l'historique.
7. Ajoute `MASTER_PROMPT.md` et `PROGRESS.md` à `.git/info/exclude` : ils ne doivent jamais être commités.
8. À la fin, vérifie avec `git log --format=%B | grep -iE "co-authored|claude|anthropic|generated with"` que la sortie est vide.

## 3. Stack technique

- **Java 25** et la **dernière version stable de Spring Boot compatible Java 25** (vérifie la version exacte). **Maven multi-modules** avec Maven Wrapper (`./mvnw`).
- Fixe toutes les versions dans le `pom.xml` parent (`dependencyManagement` et `pluginManagement`), après avoir vérifié leur compatibilité avec Java 25 et la version de Spring Boot choisie : JUnit 5, Mockito, AssertJ, Awaitility, Testcontainers, WireMock, Apache Curator et ZooKeeper, Spring for Apache Kafka, Resilience4j, Micrometer, JaCoCo.
  - Si Resilience4j n'est pas compatible avec la version de Spring Boot retenue, utilise les mécanismes de résilience natifs de Spring et documente-le dans `docs/decisions.md`.
- Client HTTP : `RestClient`. Active les **threads virtuels** (`spring.threads.virtual.enabled=true`) et explique ce choix dans `docs/decisions.md`.
- Utilise les fonctionnalités modernes de Java là où elles clarifient le code : `record` pour les messages et événements, `sealed interface` et `switch` avec pattern matching pour les types de messages, threads virtuels. Ajoute une section « Pourquoi Java 25 et ces fonctionnalités » dans `docs/decisions.md`, en abordant notamment ce qui a changé pour les threads virtuels et `synchronized` dans les versions récentes de Java.
- Le dashboard est en HTML, CSS et JavaScript **sans étape de build** (fichiers statiques servis par Spring), avec **Server-Sent Events** pour le temps réel. Pas de React ni de npm.
- Pour la conteneurisation, chaque service a un Dockerfile **multi-stage** : un stage de build Maven avec JDK 25, puis un stage d'exécution JRE 25 léger avec un utilisateur non-root et un `HEALTHCHECK` sur `/actuator/health`. **Seul Docker doit être nécessaire pour tout lancer** ; le JDK et Maven sont optionnels pour l'utilisateur.

## 4. Structure du dépôt (à respecter)

```
diner-philosophes/
├── pom.xml                         # parent : versions, modules, plugins
├── mvnw, .mvn/
├── Makefile                        # toutes les commandes de lancement (section 5)
├── scripts/
│   ├── etape.sh                    # ./scripts/etape.sh <n> [variante]  (Linux/macOS)
│   ├── etape.ps1                   # équivalent Windows PowerShell
│   ├── chaos.sh                    # tue/redémarre un conteneur au hasard
│   └── verifier-tout.sh            # build + tests + démarrage de chaque étape + smoke tests
├── .env                            # N_PHILOSOPHES=5, durées, graine…
├── commun/
│   ├── commun-core/                # LamportClock, VectorClock, événements, DTO, EventPublisher, InvariantChecker
│   └── monitor-service/            # moniteur et tableau de bord, réutilisés par toutes les étapes
├── etape-01-philosophes-gates/
│   ├── philosopher-service/
│   ├── docker-compose.yml
│   └── README.md
├── etape-02-superviseur-naif/
│   ├── philosopher-service/
│   ├── supervisor-service/
│   ├── docker-compose.yml
│   └── README.md
├── etape-03-section-critique/      # variantes sans-verrou / avec-verrou via profils Spring
├── etape-04-protocole-jetons/
├── etape-05-zookeeper/
├── etape-06-tests/                 # campagne transverse : concurrence, résilience (Toxiproxy), analyse de traces
├── etape-07-master-worker/
├── etape-08-devops/
│   ├── docker-compose.yml          # pile complète : protocole + Kafka + master-worker + observabilité
│   ├── k8s/                        # manifestes Kustomize (base + overlays)
│   └── observabilite/              # Prometheus, dashboards Grafana provisionnés
├── .github/workflows/
├── docs/                           # rapport, protocole, décisions, étapes, oral, révision (section 8)
└── README.md
```

Le code d'une étape ne modifie **jamais** celui d'une étape précédente : chaque étape a ses propres modules, qui peuvent dépendre de `commun/`. Le moniteur commun évolue de façon **rétrocompatible** : les nouveaux types d'événements et les nouvelles vues ne cassent pas les étapes précédentes.

## 5. Convention de lancement (identique pour toutes les étapes)

### Commandes

| Commande | Effet |
|---|---|
| `make build` | Construit toutes les images Docker (aucun JDK local requis) |
| `make etape1` … `make etape8` | Lance l'étape N : `docker compose -f etape-0N-…/docker-compose.yml up --build -d`, puis affiche les URL utiles |
| `make etape3-sans-verrou` / `make etape3-avec-verrou` | Les deux variantes de l'étape 3 |
| `make demo-interblocage` | Lance l'étape 2 réglée pour provoquer l'interblocage rapidement |
| `make logs` / `make down` / `make clean` | Suivre les logs / tout arrêter / supprimer conteneurs, volumes et images du projet |
| `make test` | Tests unitaires (`./mvnw test`) |
| `make test-integration` | Tests d'intégration, de concurrence et de résilience (`./mvnw verify -Pintegration`) |
| `make test-docker` | Tous les tests exécutés dans un conteneur Maven (sans JDK local) |
| `make bench` | Benchmarks de l'étape 7, avec génération des CSV et des graphiques |
| `make k8s-up` / `make k8s-down` | Cluster kind, chargement des images, déploiement, port-forward / suppression |
| `make slides` / `make rapport` | Diapositives de l'oral et rapport en PDF, générés via des conteneurs (Marp, Pandoc) |
| `make verifier` | `scripts/verifier-tout.sh` |

`scripts/etape.sh` et `scripts/etape.ps1` offrent la même chose sans `make`, pour Windows.

### Ports fixes

| Service | Port |
|---|---|
| monitor-service + dashboard | **8080** (`http://localhost:8080`) |
| philosophes 0 à 4 | 8081 à 8085 |
| supervisor-service | 8090 |
| master / workers (étape 7) | 8100 / 8101+ |
| ZooKeeper (ensemble de 3) | 2181, 2182, 2183 |
| Kafka (KRaft) | 9092 |
| Toxiproxy (API) | 8474 |
| Prometheus / Grafana | 9090 / 3000 |

### Docker Compose

- Les philosophes sont déclarés **explicitement** (`philosopher-0` … `philosopher-4`), avec des ancres YAML pour éviter la duplication. L'identifiant et la liste des pairs passent par des variables d'environnement.
- Utilise `depends_on` avec `condition: service_healthy` et des healthchecks partout.
- Chaque `docker-compose.yml` démarre aussi le moniteur commun, si bien qu'**ouvrir `http://localhost:8080` montre toujours l'étape en cours**. Le dashboard affiche en en-tête le nom de l'étape et de la variante (via la variable d'environnement `ETAPE`).
- Tous les paramètres sont réglables dans `.env` : nombre de philosophes, durées min/max de réflexion et de repas, délai entre deux fourchettes, fenêtre de course, graine aléatoire, timeouts et nombre de tentatives.

## 6. Composants communs

### `commun-core`

- `LamportClock` : thread-safe, avec `tick()` pour un événement local, `onSend()` et `onReceive(long remote)` (`max(local, remote) + 1`). Javadoc expliquant les règles et la propriété garantie (« a → b ⇒ L(a) < L(b) », mais pas la réciproque).
- `VectorClock` : utilisée pour l'analyse des traces, afin de détecter les événements concurrents. Explique dans la doc pourquoi Lamport ne suffit pas pour ça.
- Événements : un `record PhilosopherEvent(String philosopherId, EventType type, long lamport, Map<String,Long> vectorClock, Instant physicalTime, List<Integer> forks, Map<String,String> details)`. `EventType` contient au minimum `HUNGRY`, `EATING`, `DONE` (imposés par le sujet). Ajoute selon les besoins `THINKING`, `FORK_REQUESTED`, `FORK_ACQUIRED`, `FORK_RELEASED`, `TOKEN_SENT`, `TOKEN_RECEIVED`, `REQUEST_BROADCAST`, `REQUEST_RECEIVED`, `RETRY`, `TIMEOUT`, `ERROR`, en documentant ces ajouts.
- `EventPublisher` (interface), avec `HttpEventPublisher` (étapes 1 à 7) et `KafkaEventPublisher` (étape 8). La publication est **asynchrone et non bloquante** (file bornée, perte comptabilisée) : une panne du moniteur ne doit jamais bloquer un philosophe. Explique ce compromis.
- `InvariantChecker` : à partir d'une trace, vérifie la sûreté (jamais deux philosophes qui mangent avec la même fourchette, jamais deux détenteurs d'un même jeton) et calcule les métriques d'équité.

### `monitor-service` (moniteur et dashboard)

- `POST /api/events` pour la réception, plus un consommateur Kafka optionnel (profil `kafka`).
- Stockage en mémoire, borné et thread-safe.
- Reconstruction de l'historique : un tri total par `(lamport, philosopherId)`, et une vue par philosophe. Documente précisément ce que cet ordre garantit et ce qu'il ne garantit pas, en particulier à l'étape 1 où les horloges sont purement locales.
- Endpoints : `GET /api/history`, `GET /api/philosophers`, `GET /api/forks`, `GET /api/stats`, `GET /api/stream` (SSE), `GET /api/trace.json`, `GET /api/trace.csv`, `POST /api/reset`.
- Le dashboard (`http://localhost:8080`) affiche :
  1. l'en-tête avec l'étape et la variante ;
  2. une table des philosophes (état coloré : pense / a faim / mange, horloge, nombre de repas, temps d'attente courant) ;
  3. une **vue circulaire SVG** de la table, avec les philosophes, les fourchettes et jetons, et qui les détient ;
  4. une **frise chronologique** par philosophe (diagramme de Gantt des intervalles pense / a faim / mange) ;
  5. un journal des événements ordonnés par horloge logique ;
  6. des métriques : repas par philosophe, attente moyenne et maximale, **indice d'équité de Jain**, messages par repas ;
  7. une **zone d'alertes** : violation de sûreté (fourchette utilisée par deux philosophes) et **interblocage détecté**, par détection de cycle dans le graphe d'attente construit à partir des événements, avec une explication des limites de cette détection.

## 7. Les étapes

Pour **chaque** étape, en plus de ce qui est décrit ci-dessous, produis :

- `etape-0N-…/README.md` : objectif, schéma d'architecture (Mermaid), commande de lancement, **ce qu'il faut observer sur le dashboard et ce que cela démontre**, endpoints avec exemples `curl`, paramètres, limites connues.
- `docs/etapes/0N-nom.md` : ce qui a été fait et pourquoi, concepts mobilisés, choix et alternatives, pièges rencontrés et solutions.
- Les **tests** de l'étape.
- Une entrée dans `PROGRESS.md`, les commits et le tag.

**Définition de terminé, commune à toutes les étapes** : `./mvnw verify` passe ; `make etapeN` démarre et le dashboard montre le comportement attendu, vérifié avec `curl` sur `/api/stats` et `/api/philosophers` ; les deux fichiers de documentation sont écrits ; le tag est posé.

---

### Étape 1 — Philosophes gâtés (§1)

**À implémenter**
- `philosopher-service` : une boucle infinie dans un thread dédié, PENSE → A FAIM → MANGE → PENSE. Les durées sont aléatoires dans des bornes configurables, avec une graine. Aucune ressource partagée : les philosophes peuvent manger en même temps.
- Une horloge de Lamport locale incrémentée à chaque événement. Événements `HUNGRY`, `EATING`, `DONE` envoyés au moniteur.
- Endpoints : `GET /api/state`, `POST /api/pause`, `POST /api/resume` (utiles en démo), Actuator.
- La première version du moniteur et du dashboard (section 6).

**Ce que la démo doit montrer** : plusieurs philosophes mangent simultanément, l'historique est reconstruit, et les limites de l'ordre de Lamport sans communication sont explicables.

**Tests** : `LamportClock` (monotonie, `onReceive`, accès concurrents depuis plusieurs threads) ; machine à états du philosophe avec horloge, aléatoire et attente injectés ; tri et reconstruction de l'historique dans le moniteur ; contrôleurs avec MockMvc ; un test d'intégration philosophe + moniteur.

### Étape 2 — Superviseur naïf (§2)

**À implémenter**
- `supervisor-service` : l'état des fourchettes est une `HashMap` **ordinaire, non synchronisée, volontairement**. Endpoints `GET /api/forks`, `GET /api/forks/{id}` (disponible ?), `POST /api/forks/{id}/acquire` (corps `{philosopherId}`, 200 si attribuée, 409 sinon) et `POST /api/forks/{id}/release`.
- **Naïveté exigée par le sujet** : aucun contrôle global de cohérence. Le superviseur ne vérifie ni que le philosophe détient l'autre fourchette, ni qui libère, et ne décide pas si le philosophe peut manger. L'attribution fait « vérifier puis écrire » sans atomicité, avec une fenêtre de course configurable (`supervisor.race-window-ms`).
- Philosophe naïf : quand il a faim, il interroge le superviseur (« fourchette gauche disponible ? »), la demande, puis recommence pour la droite, avec un délai configurable entre les deux (`philo.delay-between-forks-ms`). Ensuite il mange, puis libère les deux.
- Moniteur : vue des fourchettes et détection d'interblocage.

**Recenser les failles par des tests** (classes `Faille*Test`, dont les assertions **constatent** la faille) :
1. **Interblocage** : les 5 philosophes prennent leur fourchette gauche (orchestration déterministe avec `CyclicBarrier`), ce qui crée une attente circulaire. Relie-la aux **4 conditions de Coffman**.
2. **TOCTOU / condition de course** : N threads demandent la même fourchette simultanément (`CountDownLatch` comme porte de départ, répété N fois), et plusieurs obtiennent « attribuée ».
3. **Libération par un non-détenteur** (vol de fourchette).
4. **Famine** : un philosophe systématiquement devancé (statistiques sur une longue exécution).
5. **Panne d'un philosophe qui tient une fourchette** : la fourchette est perdue pour toujours (pas de bail ni de timeout).
6. **Superviseur point unique de défaillance** et goulot d'étranglement.
7. **`HashMap` non thread-safe** : visibilité et modèle mémoire Java (happens-before). Explique pourquoi cela peut ne pas se manifester à chaque exécution.

**Documentation** : `docs/failles-etape-2.md`, sous forme de tableau faille → cause → condition de Coffman ou propriété violée → test qui la montre → comment la reproduire en démo → étape qui la corrige.

**Démo** : `make demo-interblocage`. Le dashboard affiche l'alerte d'interblocage et le cycle du graphe d'attente.

### Étape 3 — Section critique (§3.1, §3.2)

**À implémenter**
- Le philosophe demande les **deux fourchettes en une seule requête** : `POST /api/forks/acquire-pair` `{philosopherId}`. Le superviseur vérifie F_i et F_{(i+1) mod N} : si les deux sont libres, il réserve les deux ; sinon il refuse. Libération par `POST /api/forks/release-pair`.
- Une interface `ForkTable` avec plusieurs implémentations sélectionnées par profil Spring :
  - `sans-verrou` : vérification puis réservation non atomiques, avec la fenêtre de course configurable ;
  - `avec-verrou` : vérification et réservation dans une **section critique** protégée par `ReentrantLock` ;
  - `avec-verrou-equitable` : verrou équitable et file FIFO des demandes en attente, pour supprimer la famine.
- Dans `docs/etapes/03-section-critique.md`, compare `synchronized`, `ReentrantLock` (avec `tryLock` et timeout, et l'option d'équité) et une approche par CAS fourchette par fourchette. Montre pourquoi deux CAS séparés ne rendent pas l'acquisition de la paire atomique.
- Explique comment le serveur web traite les requêtes en parallèle (pool de threads de Tomcat ou threads virtuels) et pourquoi c'est la cause du problème.
- Explique pourquoi l'acquisition atomique de la paire **supprime l'interblocage** (condition « hold and wait » cassée), pourquoi la famine reste possible sans équité, et pourquoi **ce verrou ne vaut que dans une seule JVM**. Le montrer : avec deux répliques du superviseur, chaque instance a son propre état, et cela ouvre sur les étapes 4 et 5.

**Tests** : un test de concurrence (50 à 200 threads, porte de départ, `@RepeatedTest`) qui **montre la violation** en `sans-verrou` et **ne la montre jamais** en `avec-verrou`, avec vérification des invariants après chaque exécution. Des tests unitaires de chaque `ForkTable`.

**Démo** : `make etape3-sans-verrou` (le dashboard affiche une alerte de sûreté), puis `make etape3-avec-verrou` (aucune alerte et aucun interblocage).

### Étape 4 — Protocole distribué par jetons (§3.3), le cœur du projet

**Contraintes du sujet, impératives** : chaque philosophe est un microservice Spring Boot ; la communication passe par des messages HTTP ; **il n'y a aucun superviseur central** ; chaque philosophe P_i gère initialement la fourchette F_i et son **jeton unique** ; les jetons circulent entre philosophes ; il n'y a pas de microservice dédié aux fourchettes ; un philosophe peut demander **deux fourchettes quelconques** ; le protocole doit rester correct quand plusieurs demandes sont traitées en même temps.

**Avant de coder**, écris `docs/protocole.md` avec :
- les hypothèses du modèle (pannes, fiabilité et ordre des messages HTTP, absence d'horloge globale) ;
- la **règle d'attribution des deux fourchettes**. Implémente une interface `AttributionStrategy` avec au moins `RandomPairStrategy` et `LeastContendedStrategy`, qui choisit les fourchettes les moins demandées d'après les demandes mémorisées. Justifie la stratégie par défaut. La paire choisie est incluse dans la demande ;
- le format de chaque message : `REQUEST`, `TOKEN`, `RELEASE`, ainsi que les éventuels `ACK` et `RETRANSMIT` ;
- le pseudo-code complet, le diagramme d'états (Mermaid) et des **diagrammes de séquence** pour : un cas simple, deux demandes concurrentes pour la même fourchette, une cession de jeton, une retransmission après perte, et un philosophe lent ;
- les **arguments de correction** : sûreté (exclusion mutuelle par fourchette), absence d'interblocage, absence de famine et équité. Ce sont des esquisses de preuve rigoureuses, avec les invariants nommés ;
- la **complexité en messages** par repas, comparée à Ricart-Agrawala, Suzuki-Kasami et Chandy-Misra ;
- les algorithmes classiques dont tu t'inspires, en quoi le nôtre diffère, et ses **limites honnêtes**.

**Conception suggérée** (tu peux l'améliorer si tu le justifies dans `docs/decisions.md`) :
- **Priorité totale** des demandes selon `(horodatage de Lamport, id du philosophe)`. Tout philosophe recevant une demande met à jour son horloge, et la mémorise dans une file triée par priorité.
- **Diffusion** de `REQUEST{msgId, from, lamport, seq, forks:[a,b]}` à tous les autres philosophes, puisque le demandeur ne sait pas où se trouvent les jetons.
- **Règle de transfert** pour le détenteur du jeton F_x :
  - s'il ne mange pas et n'a pas besoin de F_x, il l'envoie à la demande de plus haute priorité qui en a besoin ;
  - s'il a faim, n'a pas encore commencé à manger, et qu'une demande **plus prioritaire** que la sienne réclame F_x, il **cède** le jeton (style wound-wait) en gardant sa propre demande en attente ;
  - s'il mange, il diffère la cession jusqu'à la fin du repas.
- **Fin de repas** : diffusion de `RELEASE{from, seq}` pour que chacun retire la demande, puis transmission de chaque jeton au demandeur suivant le plus prioritaire.
- Le **jeton porte un numéro de version** incrémenté à chaque transfert (et, si utile, le dernier `seq` servi par philosophe, à la Suzuki-Kasami, pour reconnaître les demandes périmées). Le receveur ignore toute version inférieure ou égale à celle déjà connue.
- **Transfert fiable** : l'émetteur passe le jeton à l'état `EN_TRANSIT` et ne peut plus l'utiliser ; il retransmet le même `msgId` jusqu'à l'accusé de réception. Le receveur **déduplique** par `msgId`, ce qui donne un traitement effectivement unique sur une livraison au moins une fois. Documente le cas où le receveur tombe en panne avec le jeton : perte de vivacité, détection par timeout, et pourquoi la régénération sûre d'un jeton exige un consensus. C'est une limite assumée et le pont vers l'étape 5.
- **Retransmission des demandes** : si un philosophe attend plus de `T`, il rediffuse sa demande avec le **même** horodatage et le même `seq` (opération idempotente). Utilise Resilience4j (retry avec backoff exponentiel et gigue, timeouts).
- **Concurrence dans un nœud** : un **moteur de protocole mono-thread** (`ProtocolEngine`, style acteur avec une `BlockingQueue` de messages traitée par un seul thread). Les contrôleurs HTTP ne font qu'enfiler les messages ; les envois réseau passent par un exécuteur séparé, pour que le moteur ne bloque jamais sur le réseau. Justifie ce choix face à des verrous partout. Écris le cœur sous forme de **fonction pure** `(état, message) → (nouvel état, messages à envoyer)` : c'est ce qui le rend testable unitairement de façon exhaustive.
- Découverte des pairs par variable d'environnement (`PEERS=http://philosopher-0:8080,…`), puis par le DNS stable du StatefulSet Kubernetes à l'étape 8.

**Endpoints** : `POST /protocol/request`, `POST /protocol/token`, `POST /protocol/release`, `GET /api/state` (horloge, jetons détenus et versions, file des demandes, état, statistiques). Pour les démos : `POST /admin/pause`, `POST /admin/resume`, `POST /admin/latency?ms=`, `POST /admin/drop-rate?p=` (injection de pannes).

**Moniteur** : vue des jetons (détenteur, en transit, version), vérification de sûreté en direct, métriques d'équité et nombre de messages par repas.

**Tests** :
- unitaires : ordre de priorité, mise à jour de l'horloge, chaque règle du moteur (cas nominal, conflit, cession, différé pendant le repas, version de jeton périmée, doublon de `msgId`, demande périmée), stratégies d'attribution, gestion d'erreurs, avec Mockito pour le client HTTP ;
- intégration : 5 nœuds Spring Boot démarrés dans la même JVM sur des ports aléatoires (`SpringApplicationBuilder`), tous affamés en même temps, pour vérifier que tous mangent, que les invariants de sûreté sont respectés sur toute la trace, et que l'indice d'équité dépasse un seuil ;
- concurrence : rafales de demandes simultanées, répétées.

**Démo** : `make etape4`. Le dashboard montre les jetons qui circulent, sans alerte de sûreté ni d'interblocage, avec des repas répartis équitablement. Ensuite, `POST /admin/latency` sur un nœud montre que le système reste correct, seulement plus lent.

### Étape 5 — Verrouillage distribué avec ZooKeeper (§3.4)

**À implémenter**
- Un **ensemble ZooKeeper de 3 nœuds** dans Docker Compose (quorum), et des philosophes qui utilisent **Apache Curator**.
- Une fourchette correspond à un `InterProcessMutex` sur `/diner/forks/{i}`, avec la même stratégie d'attribution qu'à l'étape 4 pour que la comparaison soit honnête. L'acquisition des deux fourchettes se fait **dans l'ordre croissant des indices** (ordonnancement des ressources, contre l'attente circulaire), avec timeout et backoff. Compare avec `InterProcessMultiLock`.
- Explique et montre les mécanismes internes : znodes éphémères et séquentiels, observation du seul prédécesseur (pas d'effet de troupeau), file FIFO donc équité, **expiration de session qui libère les verrous d'un philosophe en panne** (à comparer avec les étapes 2 et 4), protocole ZAB, leader et quorum `2f+1`.
- **Piège à traiter** : une session expirée pendant le repas fait que le philosophe croit encore détenir un verrou qu'il a perdu. Explique le **jeton de clôture** (fencing token, par exemple le numéro séquentiel du znode) et implémente au minimum la détection de perte de connexion (`ConnectionStateListener`).
- Démo : `docker compose exec` avec `zkCli.sh` pour voir les znodes en direct ; arrêt du leader ZooKeeper pour montrer la réélection et la continuité du service ; arrêt d'un philosophe pour montrer la libération automatique de ses fourchettes.
- Mentionne que Kafka récent n'utilise plus ZooKeeper (KRaft), et pourquoi.

**Comparaison** : `docs/comparaison-zookeeper.md`, avec **le même scénario de charge** exécuté sur les étapes 4 et 5. Mesures : repas par seconde, latence d'acquisition (moyenne et p95), messages par repas, indice d'équité, comportement lors de la panne d'un philosophe et lors d'une partition réseau. Ajoute une analyse qualitative : complexité, dépendance à une infrastructure, tolérance aux pannes, sûreté, et dans quel cas choisir chaque approche.

**Tests** : intégration avec Testcontainers (conteneur ZooKeeper), concurrence (jamais deux détenteurs), et panne (session expirée, puis vérification que le verrou est libéré).

### Étape 6 — Stratégie de tests (§4)

Les tests unitaires vivent dans chaque module. Ce dossier contient la **campagne transverse** et l'analyse :

1. **Tests unitaires** (JUnit 5 + Mockito) : récapitulatif de ce qui est couvert pour un philosophe (demandes horodatées, gestion des jetons, attribution et libération, erreurs). Rapport de couverture JaCoCo agrégé.
2. **Tests d'intégration** : plusieurs microservices ensemble (nœuds en JVM et images Docker via Testcontainers) ; diffusion des demandes, transfert de jetons, coordination. Utilise les outils de test Spring Boot (`@SpringBootTest`, `@DynamicPropertySource`, `@ServiceConnection` quand c'est pertinent).
3. **Tests de concurrence** : demandes simultanées massives ; vérification à partir de la trace qu'**aucune fourchette n'est jamais attribuée à deux philosophes en même temps**, avec `InvariantChecker`. Répétitions nombreuses.
4. **Tests de résilience** : **Toxiproxy** (module Testcontainers) placé entre les philosophes pour injecter de la latence, des timeouts, des coupures et une bande passante réduite ; WireMock pour simuler des pairs défaillants (500, réponses lentes, connexion coupée) ; arrêt et redémarrage de conteneurs. Pour chaque scénario, vérifie que la sûreté est **toujours** préservée et que la vivacité se rétablit après la panne (Awaitility). Documente les cas où elle ne se rétablit pas, et pourquoi.
5. **Analyse des traces** : un outil (classe `main` ou test) qui lit `trace.json` et produit un rapport : violations, temps d'attente, équité, messages.
6. **`docs/analyse-tests.md`** :
   - tableau propriété → type (sûreté ou vivacité) → vérifiée par quel test → niveau de confiance ;
   - ce que les tests **ne peuvent pas** prouver (« les tests montrent la présence de bogues, pas leur absence »), l'explosion des entrelacements et le non-déterminisme ;
   - ce qui exigerait une **vérification formelle** (model checking, TLA+). **Bonus si le temps le permet** : une spécification TLA+ du protocole de l'étape 4 dans `docs/formel/`, vérifiée avec TLC lancé dans Docker sur 3 philosophes, avec les invariants et la propriété de vivacité, et un compte-rendu ;
   - résultats chiffrés : nombre de tests, durée, couverture, et limites de la stratégie.

Profils Maven : `mvn test` lance les tests unitaires seuls ; `mvn verify -Pintegration` lance tout. Utilise les tags JUnit `integration`, `concurrence` et `resilience`.

### Étape 7 — Architecture Master–Worker sur un graphe (§5)

**À implémenter**
- Un service `graph-compute` (le philosophe étendu), avec un rôle `MASTER` ou `WORKER` défini par une variable d'environnement. Bonus : élection du master avec Curator `LeaderLatch` si ZooKeeper est présent.
- Un **générateur de graphes** (Erdős–Rényi et Barabási–Albert pour une distribution en loi de puissance), avec graine et taille paramétrables, et chargement depuis un fichier de liste d'arêtes.
- **Calcul des degrés** :
  1. Architecture : le master découpe le graphe, crée des tâches `{jobId, taskId, attempt, partition}`, les distribue en HTTP et agrège les résultats.
  2. Partitionnement : compare un partitionnement **par sommets** (hachage ou plages) et un partitionnement **par arêtes**. Choisis-en un et justifie-le, en précisant **exactement les données envoyées à chaque worker**.
  3. Les workers calculent les degrés de leurs nœuds (graphe orienté : degrés entrant et sortant, sinon degré simple).
  4. Agrégation et **absence de double comptage** pour les arêtes qui traversent deux partitions : explique le mécanisme (chaque arête est attribuée à une seule partition, ou chaque sommet a un seul propriétaire qui reçoit toute sa liste d'adjacence), et prouve-le par un test qui compare au calcul séquentiel.
  5. Communication entre microservices en HTTP ici, puis via Kafka à l'étape 8.
  6. **Pannes** : heartbeat des workers, timeout par tâche, **relance** sur un autre worker, résultats **idempotents** (le premier résultat d'un `taskId` gagne et les doublons tardifs sont ignorés), et **exécution spéculative** des tâches lentes (comme les tâches de secours de MapReduce). Un test montre qu'un worker tué ou lent ne fausse pas le résultat.
  7. **Performances** : `make bench` fait varier le nombre de workers (1, 2, 4, 8) et la taille du graphe (par exemple 10⁴, 10⁵ et 10⁶ arêtes), en plusieurs mesures après un échauffement. Il produit des CSV, puis des graphiques PNG (script Python et matplotlib exécuté dans un conteneur) : temps, accélération et efficacité. `docs/performances.md` analyse les résultats : loi d'Amdahl, coût de la sérialisation et du réseau, déséquilibre de charge dû aux sommets de fort degré, et seuil à partir duquel la distribution devient rentable.
- **Accessibilité** (s → t dans un graphe orienté) : un **BFS parallèle synchrone par niveaux** (modèle BSP). Le master tient la frontière, les workers propriétaires des sommets l'étendent et renvoient la frontière suivante, et le master fusionne les sommets visités. Le calcul s'arrête dès que t est atteint ou que la frontière est vide. Analyse le nombre de super-étapes (lié à la distance de s à t), les messages échangés et les limites. En bonus, un BFS bidirectionnel. Tests de correction : comparaison avec un BFS séquentiel sur de nombreux graphes aléatoires (tests par propriétés, par exemple avec jqwik).

**Démo** : `make etape7`. On lance un job depuis le dashboard ou avec `curl`, on suit la progression des tâches, on tue un worker en cours de calcul, et on constate que le résultat reste correct.

### Étape 8 — DevOps (§6)

**À implémenter**
- **Docker** : vérifie que tous les Dockerfiles sont multi-stage, non-root, avec healthcheck et images légères. `etape-08-devops/docker-compose.yml` lance la pile complète.
- **Kafka** (mode KRaft, sans ZooKeeper) pour la **communication asynchrone** :
  - topic `philosopher-events` : les philosophes publient, le moniteur consomme (profil `kafka`, grâce à l'interface `EventPublisher` de l'étape 1) ;
  - topics `graph-tasks` et `graph-results` pour le Master–Worker : les workers forment un groupe de consommateurs, si bien que la répartition et le **rééquilibrage en cas de panne** sont pris en charge par Kafka ; le commit des offsets se fait après traitement (livraison au moins une fois), d'où l'idempotence nécessaire ;
  - explique dans `docs/decisions.md` pourquoi le protocole de l'étape 4 reste en HTTP (contrainte du sujet et nature synchrone de l'échange) et ce que Kafka apporte ailleurs : découplage, persistance, rejeu, consommateurs multiples. Aborde aussi le rôle des partitions et des clés de message dans l'ordre des messages.
- **Kubernetes** (avec `kind`) : manifestes Kustomize avec une base et des overlays.
  - Philosophes en **StatefulSet** avec un **Service headless**, pour un DNS stable (`philosopher-0.philosopher…`) qui sert à la découverte des pairs ; explique pourquoi pas un Deployment.
  - Moniteur en Deployment avec Service. Kafka et ZooKeeper en StatefulSet, dans une version simple, mono-nœud pour Kafka.
  - ConfigMap et Secrets, probes de liveness et readiness sur Actuator, requests et limits, `PodDisruptionBudget`.
  - `make k8s-up` crée le cluster, charge les images, applique les manifestes et ouvre les port-forwards.
- **CI/CD avec GitHub Actions** :
  - `ci.yml` (sur push et PR) : build, tests unitaires, tests d'intégration (Testcontainers), rapport JaCoCo en artefact, cache Maven ;
  - `docker.yml` (sur tag) : build et push des images sur GHCR ;
  - `k8s-smoke.yml` : cluster kind dans la CI, déploiement, smoke test (le dashboard répond et des repas ont lieu).
  - Les workflows doivent être valides syntaxiquement ; teste-les localement avec `act` si c'est disponible.
- **Supervision** : Actuator et Micrometer avec export Prometheus. **Métriques métier** : repas, temps d'attente (histogramme), messages envoyés et reçus, retransmissions, jetons cédés, violations détectées. Prometheus, et **Grafana avec un dashboard provisionné automatiquement** (pas de configuration manuelle).
- **Journalisation** : logs structurés JSON (logging structuré natif de Spring Boot), avec un MDC qui contient `philosopherId`, `lamport` et `msgId`, pour pouvoir suivre un message de bout en bout. Bonus : traçage distribué (Micrometer Tracing avec OpenTelemetry vers Jaeger ou Zipkin) pour visualiser la propagation d'une demande entre les philosophes.
- **Gestion des pannes** : politiques de redémarrage, `scripts/chaos.sh` (tue un philosophe ou un worker au hasard), et un scénario documenté de ce qu'on observe dans Grafana et dans le dashboard.

**Documentation** : `docs/devops.md` décrit le schéma de déploiement, le pipeline CI/CD, l'observabilité, la reproductibilité et les limites.

### Étape 9 — Livrables et préparation de l'oral (§7)

1. **`README.md` racine** : présentation du projet ; prérequis (Docker seulement, ou JDK 25 et Maven en option) ; démarrage rapide en 3 commandes ; **tableau des étapes** (étape, ce qu'elle montre, commande, URL, tag git) ; ports ; tests ; Kubernetes ; dépannage (ports occupés, mémoire Docker, Windows).
2. **`docs/rapport.md`** (rapport technique, avec `make rapport` pour le PDF) : introduction ; architecture globale (schémas Mermaid) ; une partie par étape (problème, solution, choix, résultats) ; le protocole conçu ; la comparaison avec ZooKeeper ; la stratégie de tests et ses résultats ; Master–Worker et performances ; DevOps ; **difficultés rencontrées et solutions apportées** ; limites et perspectives ; références.
3. **`docs/resultats-tests.md`** : résultats obtenus (nombre de tests, couverture, scénarios de concurrence et de panne, et ce qu'on y observe).
4. **Oral** dans `docs/oral/` :
   - `slides.md` : diapositives **Marp** pour 15 à 20 minutes, environ 15 à 20 diapositives, avec schémas, captures du dashboard et chiffres clés. `make slides` génère le PDF et le PPTX ;
   - `plan.md` : plan minuté, avec pour chaque diapositive le message clé et **le texte de ce que je dis** ;
   - `demo.md` : scénario de démonstration pas à pas avec les commandes exactes, l'ordre et ce qu'il faut montrer à l'écran. Il couvre l'interblocage de l'étape 2, la course de l'étape 3 sans verrou puis sa correction, le protocole à jetons sous charge avec injection de latence, la panne d'un philosophe sur l'étape 4 puis sur l'étape 5 (avec la différence), un job Master–Worker avec un worker tué, et Grafana. Pour chaque démo, un **plan B** si elle échoue (captures ou traces préenregistrées dans `docs/oral/secours/`).
5. **Compréhension profonde** :
   - `docs/questions.md` : **au moins 100 questions de jury avec des réponses détaillées**, classées par thème :
     - horloges logiques (Lamport, vectorielles) et ordre des événements ;
     - concurrence, sections critiques, verrous, moniteurs et modèle mémoire Java ;
     - exclusion mutuelle distribuée ;
     - interblocage (Coffman), famine et équité ;
     - notre protocole à jetons ;
     - ZooKeeper, Curator, consensus et verrous distribués ;
     - tests et leurs limites, et vérification formelle ;
     - Master–Worker, partitionnement et parallélisme ;
     - Spring Boot, Java 25 et threads virtuels ;
     - Kafka ; Docker ; Kubernetes ; CI/CD et observabilité.

     Privilégie les questions en « pourquoi », « que se passe-t-il si » et « pourquoi pas X », plutôt que les définitions de cours. Exemples : « Pourquoi une horloge de Lamport ne permet-elle pas de savoir si deux événements sont concurrents ? » ; « Que se passe-t-il si l'accusé de réception d'un transfert de jeton est perdu ? » ; « Pourquoi `synchronized` ne suffit-il plus avec deux instances du superviseur ? » ; « Pourquoi l'ordre croissant d'acquisition empêche-t-il l'interblocage ? » ; « Pourquoi Kafka garantit-il l'ordre seulement par partition ? ».
   - `docs/questions-pieges.md` : les faiblesses réelles de notre solution (perte de jeton, hypothèses sur le réseau, ce qui n'est pas prouvé, compromis de simplicité…) et **comment y répondre honnêtement**.
   - `docs/revision/` : **une fiche par concept et par outil** (1 à 2 pages chacune) : définition, intuition, comment c'est utilisé dans notre projet (avec les fichiers et classes), fonctionnement interne dans les grandes lignes, alternatives, limites, et 3 questions d'auto-évaluation.
   - `docs/carte-du-code.md` : pour chaque classe importante, son rôle, ses collaborateurs, les invariants qu'elle maintient et **ce qu'il faut savoir en dire à l'oral**. Ajoute un parcours de lecture recommandé du code, dans l'ordre.
   - `docs/glossaire.md`.

## 8. Contrôle final (obligatoire avant de me rendre la main)

1. Partir d'un **clone propre** du dépôt (`git clone` dans un dossier temporaire), puis lancer `make build`, `make test`, `make test-integration`, et `make etapeN` pour chaque étape avec des smoke tests en `curl`, puis `make down`. C'est ce que fait `scripts/verifier-tout.sh`.
2. `git log` : beaucoup de petits commits, les 9 tags présents, et la vérification de la règle Git n° 8 (aucune attribution).
3. Relis le sujet section par section et produis `docs/couverture-sujet.md` : une checklist de chaque exigence du sujet, avec où elle est traitée (fichiers, tests, documentation) et son statut.
4. Mets `PROGRESS.md` à jour.

Puis donne-moi un **récapitulatif** : ce qui est fait ; ce qui n'a pas pu être vérifié dans ton environnement et pourquoi ; les commandes pour tout lancer ; les points du projet les plus susceptibles d'être attaqués par le jury.

Enfin, **propose-moi un oral blanc** : tu joues le jury, tu me poses les questions une par une sans donner la réponse, tu attends ma réponse, tu la corriges franchement en me disant ce qui manque, et tu insistes sur mes points faibles.