# Faiblesses réelles et comment y répondre honnêtement

| Faiblesse | Réponse honnête |
|---|---|
| **Perte d'un jeton** : un nœud qui tombe avec un jeton bloque ses demandeurs | Vrai, assumé et testé (`ProtocolNodeClusterTest.limite…`). La sûreté tient, la vivacité non. Régénérer exige un consensus (sinon deux jetons). ZooKeeper (étape 5) lève cette limite par sessions éphémères. |
| **État en mémoire** : un redémarrage perd jetons et demandes | Vrai. Il faudrait journaliser (WAL) + consensus ; hors périmètre. |
| **ACK = « reçu »**, pas « traité » | Un crash entre l'ACK et le traitement perd le jeton : même limite. |
| **Équité non prouvée formellement** | Esquisse rigoureuse + tests + mesures (Jain ≈ 0,999). Un modèle TLA+ est esquissé dans `docs/formel/` mais **non exécuté** ici. |
| **Hypothèses réseau** : réseau finalement fiable, messages retransmis | Nécessaires à la vivacité ; la sûreté n'en dépend pas (versions, doublons ignorés). |
| **Le moniteur n'est pas un oracle** | Sûreté vérifiée sur l'heure physique d'une même machine ; en vrai multi-machine il faudrait des horloges synchronisées ou des vecteurs. |
| **Détection d'interblocage** | Dépend d'événements observés avec retard et d'un cycle persistant sur deux calculs. |
| **Démo d'interblocage probabiliste** (étape 2) | Les JVM démarrent avec quelques secondes d'écart ; le test unitaire, lui, est déterministe. |
| **Distribution du Master-Worker non rentable** | Mesuré honnêtement : calcul trivial, coût de sérialisation dominant (voir `performances.md`). Rentable pour des calculs plus lourds. |
| **Une seule machine pour les mesures** | Pas de vrai réseau ; les workers se partagent les cœurs. |
| **Comparaison jetons/ZooKeeper** : une exécution de 60 s | Indicative ; p95 non mesuré finement. |
| **Compose, Kubernetes, CI non exécutés** | Plugin `docker compose`, kind, kubectl, act absents ; images vérifiées par `docker run`, YAML validé syntaxiquement. |
| **Pas de fencing côté ressource** (étape 5) | Détection de perte de session + jeton exposé ; la ressource « manger » n'écrit rien. |
| **Pas de traçage distribué** (bonus) | Non fait. |
| **Simplicité vs performance** | Diffusion à tous (O(N) messages) plutôt qu'un annuaire : choix de simplicité défendable à N=5. |
| **Tests IT longtemps non exécutés** | Découvert tard : surefire ne lançait pas les `*IT` ; corrigé dans le POM parent (`includes`) et tout relancé. |
