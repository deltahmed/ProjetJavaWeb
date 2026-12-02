# Étape 6 — Stratégie de tests (§4)
Voir `docs/analyse-tests.md` (pyramide, propriétés, limites) et `docs/resultats-tests.md` (chiffres).
- Module `etape-06-tests` : `TraceAnalyzer` (lit `trace.json`), `TransportWireMockTest` (500, connexion coupée, lenteur, reprise), `ToxiproxyClusterTest` (5 nœuds HTTP derrière Toxiproxy : latence, bande passante, coupure; sûreté toujours ok, vivacité rétablie).
- Pièges : plusieurs `application.properties` sur le classpath du module (le premier masque les autres) ⇒ arguments de ligne de commande; `FailleHashMapTest` pouvait bloquer la JVM (HashMap corrompue ⇒ boucle) ⇒ threads daemon et `join` borné.
- Cas où la vivacité ne revient pas : détenteur de jeton définitivement mort (`ProtocolNodeClusterTest.limite…`).
