# Décisions de conception

Chaque entrée : contexte, décision, alternatives écartées.

## D1 — Java 25, Spring Boot 4.1.2 et threads virtuels
- **Contexte** : le sujet laisse libre le choix de la version ; l'exigence est « Java 25 + dernière version stable de Spring Boot compatible ».
- **Décision** : Java 25 (LTS), Spring Boot 4.1.2 (Spring Framework 7, Jackson 3, Tomcat 11), vérifiée sur Maven Central.
- **Threads virtuels** (`spring.threads.virtual.enabled=true`) : chaque requête HTTP s'exécute sur un thread virtuel, bon marché. Utile quand les handlers *attendent* (acquire de fourchette, appels HTTP entre philosophes).
  Depuis Java 24 (JEP 491), `synchronized` n'« épingle » plus le thread porteur : un thread virtuel bloqué dans un bloc `synchronized` libère son thread porteur, ce qui était le principal piège de Java 21.
  Les threads virtuels ne rendent **pas** le code thread-safe : les courses de l'étape 3 existent tout autant.
- **Fonctionnalités modernes utilisées** : `record` (messages, événements), `sealed interface` + `switch` à motifs (types de messages, étape 4), `RandomGenerator` injectable.
- **Écarté** : Java 21 (plus ancien, `synchronized` épingle encore) ; programmation réactive (WebFlux) : complexité inutile ici.

## D2 — Un seul Dockerfile paramétré
- **Décision** : `Dockerfile` à la racine, `--build-arg MODULE=<chemin Maven>`, multi-stage (JDK 25 puis JRE 25 alpine, utilisateur non-root, `HEALTHCHECK` sur `/actuator/health`).
- **Pourquoi** : tous les services ont exactement les mêmes exigences ; 15 Dockerfiles identiques seraient du bruit.
- **Écarté** : un Dockerfile par service (duplication).

## D3 — Le moniteur publie un jar `-exec`
- Le plugin Spring Boot remplace le jar du module par un « fat jar » inutilisable comme dépendance. Le classifier `exec` laisse le jar simple, ce qui permet aux tests d'intégration des étapes de démarrer un vrai moniteur dans la même JVM.

## D4 — Publication des événements asynchrone, non bloquante, avec perte comptée
- File bornée + thread d'envoi ; file pleine ⇒ événement abandonné et compté. Une panne du moniteur ne doit jamais bloquer un philosophe. Contrepartie : la trace peut avoir des trous (numéros de Lamport manquants).
- **Écarté** : envoi synchrone (un moniteur lent ralentirait la mesure elle-même).

## D5 — Identifiants de philosophes textuels (« P0 »…)
- Lisibles dans les logs et le dashboard ; l'index de fourchette reste un entier.

## D6 — Protocole : acquisition ordonnée + jeton verrouillé plutôt que « wound-wait »
- **Contexte** : le prompt suggérait de céder un jeton à une demande plus prioritaire quand on a faim.
- **Décision** : on demande toujours le plus petit indice d'abord et on ne cède jamais un jeton verrouillé. L'absence d'interblocage découle de l'ordre total des ressources ; pas de retour en arrière.
- **Écarté** : wound-wait (preuve plus longue, cessions en cascade, jetons qui font des allers-retours).

## D7 — Moteur pur + acteur mono-thread
- Fonction `(état, entrée) → (état, effets)` testable exhaustivement et sur un réseau simulé déterministe ; un seul thread par nœud pour l'état. Écarté : verrous partout.

## D8 — Stratégie par défaut `least-contended`
- Répartit la charge ; la correction n'en dépend pas ; `ring` et `random` restent disponibles pour comparer (étape 5).

## D9 — Le protocole reste en HTTP
- Contrainte du sujet (messages HTTP) et échange synchrone avec accusé (2xx). Kafka apporte découplage, persistance, rejeu et consommateurs multiples : utilisé ailleurs (événements, tâches du Master-Worker, étape 8).

## D10 — Kafka : clients natifs plutôt que Spring for Apache Kafka
- `kafka-clients` directement (producteur/consommateur dans des threads dédiés) : contrôle explicite du commit d'offset (après traitement), du `max.block.ms` (ne jamais bloquer un philosophe) et de l'absence de dépendance de plus. Écarté : `@KafkaListener` (plus concis mais cache le moment du commit, central à expliquer à l'oral).

## D11 — Ce que Kafka apporte, et pourquoi le protocole reste en HTTP
- Le protocole de l'étape 4 reste en **HTTP** : contrainte du sujet et échange synchrone avec accusé (2xx). Kafka apporte **découplage** (le moniteur peut tomber), **persistance** et **rejeu** (`earliest`), **plusieurs consommateurs** sur le même flux, et pour le Master-Worker la **répartition par groupe de consommateurs** avec **rééquilibrage** automatique.
- **Partitions et clés** : l'ordre n'est garanti que dans une partition ; clé = id du philosophe ⇒ événements d'un philosophe ordonnés, pas entre philosophes (rôle des horloges de Lamport). Clé = jobId/taskId pour les tâches.
- **Au moins une fois** : offset validé après traitement ⇒ doublons possibles ⇒ résultats idempotents (premier résultat d'un taskId gagnant).

## D12 — Profil kafka ajouté au module de l'étape 7
- Exception à « une étape ne modifie pas la précédente » : un profil Spring `kafka` additif (HTTP reste le défaut, tests inchangés) évite de dupliquer tout le Master-Worker.

## D13 — Observabilité
- Micrometer + Prometheus (`/actuator/prometheus`) ; décorateur `MetricsEventPublisher` : les événements métier deviennent compteurs/histogramme sans toucher au protocole. Logs JSON natifs Spring Boot (`logging.structured.format.console=logstash`) + MDC `philosopherId`, `lamport`, `msgId`. Traçage distribué (OpenTelemetry/Zipkin) : **non fait** (bonus).
