# Étape 6 — Stratégie de tests

## 1. Pourquoi une étape dédiée
Un système concurrent et distribué ne se vérifie pas par quelques cas : les défauts dépendent des entrelacements, des pertes et des lenteurs. Cette étape rassemble la **campagne transverse**.

## 2. La pyramide
| Niveau | Exemples | Rôle |
|---|---|---|
| Unitaire (JUnit 5, Mockito, AssertJ) | `ProtocolEngineTest`, `LamportClockTest` | une règle à la fois, déterministe |
| Réseau simulé | `SimulatedNetworkTest` | moteurs purs + pertes, doublons, désordre à graine ; invariants après chaque pas |
| Intégration | `FiveNodesIT`, `DeadlockIT`, `ZkForkAccessIT` | vrais services Spring (ports aléatoires), vrai ZooKeeper en mémoire |
| Concurrence | `PairCourseConcurrencyTest` | porte de départ + répétitions |
| Résilience | `TransportWireMockTest`, `ToxiproxyClusterTest` | pairs défaillants, latence, coupures |
| Analyse de trace | `TraceAnalyzer` | lit `trace.json` après coup |
Tags JUnit : `integration`, `concurrence`, `resilience`. `mvn test` = unitaires seuls ; `mvn verify -Pintegration` = tout.

## 3. Techniques
- **Tout le non-déterminisme est injecté** (`Clock`, `RandomGenerator` à graine, `Sleeper`) : jamais de vrai `Thread.sleep` en unitaire.
- **Porte de départ** (`CountDownLatch`) : tous les threads partent au même instant ⇒ maximise la contention.
- **`@RepeatedTest`** : un entrelacement rare apparaît à force de répétitions.
- **Awaitility** : on attend « jusqu'à ce que » une condition soit vraie (vivacité), avec délai max.
- **WireMock** : simule un pair précis (500 puis 200, connexion coupée, réponse plus lente que le timeout).
- **Toxiproxy** (Testcontainers) : proxy TCP entre les 5 philosophes ; toxics : latence 800 ms, bande passante 2 Ko/s, coupure totale d'un nœud 5 s. Vérifie : **sûreté toujours**, **vivacité rétablie** après la panne.
- **Test par propriétés** (jqwik, étape 7) : on énonce la propriété, le framework génère des cas et réduit le contre-exemple.

## 4. Sûreté vs vivacité
- **Sûreté** : « rien de mauvais n'arrive » (jamais deux mangeurs d'une fourchette). Une violation se voit sur une trace finie.
- **Vivacité** : « quelque chose de bon finit par arriver » (tout philosophe affamé mange). On ne peut qu'observer qu'elle se rétablit dans un horizon fini.

## 5. Ce que les tests ne prouvent pas
- « Les tests montrent la présence de bogues, pas leur absence » (Dijkstra).
- **Explosion des entrelacements** : nombre exponentiel d'ordonnancements possibles.
- **Non-déterminisme** : une course peut n'apparaître qu'une fois sur un million.
- La vivacité n'est pas réfutable par un test fini.
Ce qui exigerait une **vérification formelle** : model checking TLA+/TLC, 3 philosophes, invariants de sûreté + vivacité sous équité faible (esquisse `docs/formel/Jetons.tla`, non exécutée ici).

## 6. Cas où la vivacité ne revient pas
Détenteur de jeton définitivement mort : test « Limite » (`ProtocolNodeClusterTest`) montre qu'un philosophe reste sans manger tandis que la sûreté tient.

## 7. Pièges rencontrés (honnêtement)
- Les classes `*IT` n'étaient **pas exécutées** par surefire ; corrigé dans le POM parent (`includes`).
- Plusieurs `application.properties` sur un même classpath (le premier masque les autres) ⇒ arguments de ligne de commande.
- `FailleHashMapTest` pouvait bloquer la JVM ⇒ threads daemon, `join` borné.
- Un test flaky (`times(1)` alors que deux diffusions ont lieu).

## 8. Résultats
431 tests, 0 échec, couverture lignes de 45 à 98 % selon les modules (`docs/resultats-tests.md`).
