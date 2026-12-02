# Questions de jury (avec réponses)


## Horloges logiques et ordre des événements

**1. Pourquoi une horloge de Lamport ne permet-elle pas de savoir si deux événements sont concurrents ?**  
Lamport garantit a → b ⇒ L(a) < L(b), pas la réciproque. Deux événements concurrents peuvent avoir L(a) < L(b) sans lien causal : seul l'ordre est un ordre total arbitraire. Les horloges vectorielles donnent l'équivalence (V(a) < V(b) ⇔ a → b) et détectent la concurrence (ni V(a) ≤ V(b) ni V(b) ≤ V(a)).

**2. Quelle est la règle exacte de mise à jour de Lamport ?**  
Événement local ou envoi : L ← L + 1 (et le message porte L). Réception : L ← max(L, L_reçu) + 1. Dans le code : LamportClock.tick / onReceive (AtomicLong, thread-safe).

**3. À l'étape 1, que vaut l'ordre (lamport, id) du moniteur ?**  
Les philosophes ne communiquent pas : chaque horloge est locale, donc l'ordre total n'a aucune valeur causale entre philosophes. Il est déterministe et respecte l'ordre local de chacun, rien de plus.

**4. Pourquoi départager par l'identifiant quand deux horloges sont égales ?**  
Pour obtenir un ordre TOTAL (deux demandes simultanées doivent avoir une priorité distincte). Le couple (ts, id) est unique : tous les nœuds ordonnent pareil.

**5. Que fait l'horloge vectorielle à la réception d'un message ?**  
Fusion composante par composante (max) puis incrément de sa propre composante. VectorClock.onReceive. Taille O(N) par message : le coût de la précision.

**6. Comment compare-t-on deux vecteurs ?**  
V ≤ W si toutes les composantes de V ≤ celles de W ; BEFORE si ≤ et ≠, CONCURRENT si ni l'un ni l'autre. VectorClock.compare.

**7. Pourquoi avoir ajouté advanceTo à LamportClock ?**  
Le moteur de protocole pur garde sa propre valeur de Lamport ; advanceTo synchronise l'horloge qui estampille les événements sans ajouter +1 (monotone, jamais de recul).

**8. L'heure physique suffit-elle à ordonner les événements ?**  
Non : dérive, absence de synchronisation parfaite. Sur une même machine elle sert à vérifier l'exclusion mutuelle observable (InvariantChecker) ; entre machines il faudrait NTP/PTP et des bornes d'erreur.

**9. Pourquoi estampiller EATING après l'acquisition et DONE avant la libération ?**  
L'intervalle [EATING, DONE] est alors inclus dans l'intervalle réel de possession : si deux intervalles se chevauchent sur une fourchette, c'est une vraie violation, pas un faux positif.

**10. Que garantit l'ordre total (lamport, id) pour la priorité des demandes ?**  
Un nouvel horodatage est strictement supérieur à tout ce que le nœud a vu : il ne peut pas doubler une demande déjà connue. C'est la base de l'argument d'équité.

**11. Dans quel cas les vecteurs sont-ils utiles dans ce projet ?**  
Jointes aux messages et aux événements, elles permettent l'analyse de traces (détecter si deux repas sont causalement ordonnés ou concurrents). Le protocole lui-même n'en a pas besoin : Lamport suffit pour la priorité.


## Concurrence, sections critiques, verrous, modèle mémoire Java

**12. Pourquoi le superviseur naïf viole-t-il l'exclusion mutuelle ?**  
Vérifier puis écrire n'est pas atomique (TOCTOU) : deux threads Tomcat voient « libre » avant que l'un écrive. La fenêtre de course (race-window-ms) rend l'entrelacement reproductible.

**13. Qu'est-ce qu'un TOCTOU ?**  
Time-of-check to time-of-use : l'état vérifié a changé au moment de l'utiliser. Cure : rendre vérifier+agir indivisibles (verrou, CAS).

**14. Pourquoi une HashMap partagée est-elle dangereuse même sur des clés différentes ?**  
Redimensionnement et chaînage concurrents peuvent perdre des écritures voire créer des boucles ; sans happens-before aucune garantie de visibilité. FailleHashMapTest constate des écritures perdues et parfois un thread bloqué.

**15. Pourquoi ce test peut-il ne pas échouer à chaque exécution ?**  
Le modèle mémoire Java n'impose pas de visibilité sans synchronisation mais ne l'interdit pas : le résultat dépend de l'entrelacement, du JIT, du nombre de cœurs. Une exécution verte ne prouve rien ; le test est ignoré (assumeTrue) s'il n'observe rien.

**16. Qu'est-ce que happens-before ?**  
Relation du modèle mémoire : si A happens-before B, les écritures de A sont visibles par B. Créée par unlock→lock sur le même moniteur, écriture/lecture volatile, Thread.start/join, etc.

**17. synchronized, ReentrantLock, CAS : comparez.**  
synchronized : simple, libération automatique. ReentrantLock : tryLock avec délai, interruptible, équité optionnelle, mais unlock en finally obligatoire. CAS : non bloquant, atomique sur UNE variable ; deux CAS séparés ne rendent pas une paire atomique.

**18. Pourquoi deux CAS séparés ne rendent-ils pas l'acquisition de la paire atomique ?**  
Entre le CAS sur F0 réussi et le CAS sur F1, un état intermédiaire est visible ; si le second échoue il faut défaire le premier (fenêtre où un voisin voit F0 occupée à tort). Il faudrait un CAS sur un état unique (ex. bitmap dans un AtomicLong).

**19. Pourquoi tryLock avec délai plutôt que lock() ?**  
Un thread ne reste pas bloqué indéfiniment ; en cas d'échec la requête est refusée (409) et le philosophe réessaie.

**20. Que change le verrou équitable (new ReentrantLock(true)) ?**  
Les threads obtiennent le verrou dans l'ordre d'arrivée. Insuffisant seul pour l'équité métier : d'où la file FIFO des philosophes en attente dans FairForkTable.

**21. Comment Tomcat traite-t-il les requêtes ? Pourquoi est-ce la cause du problème ?**  
Un thread (ou thread virtuel) par requête : deux acquire-pair s'exécutent réellement en parallèle sur le même objet. Sans exclusion, l'entrelacement vérifier/écrire est possible.

**22. Les threads virtuels rendent-ils le code thread-safe ?**  
Non : seulement moins coûteux. Plus de requêtes concurrentes, donc les courses sont plus probables, pas moins.

**23. Qu'a changé Java 24 (JEP 491) pour synchronized et les threads virtuels ?**  
Un thread virtuel bloqué dans un bloc synchronized ne bloque plus son thread porteur (plus d'épinglage dans ce cas) : principal piège de Java 21 levé. Les appels natifs/foreign restent des cas d'épinglage.

**24. Pourquoi un acteur mono-thread par nœud plutôt que des verrous partout ?**  
L'état n'est jamais partagé : pas de course, pas d'interblocage interne, raisonnement séquentiel conforme aux preuves. Coût : débit borné par un thread, suffisant ici.

**25. Qu'est-ce qu'une fonction pure et pourquoi pour le moteur ?**  
Même entrée ⇒ même sortie, sans effet de bord. ProtocolEngine.step(état, entrée) → (état, effets) se teste exhaustivement et s'exécute sur un réseau simulé déterministe.

**26. Pourquoi ne jamais appeler le réseau sous verrou ?**  
Deux nœuds s'appelant mutuellement en tenant chacun leur verrou s'interbloquent. L'acteur n'appelle jamais le réseau : il émet des effets exécutés par d'autres threads.

**27. Pourquoi les tests unitaires n'utilisent-ils jamais Thread.sleep ?**  
Lents et non déterministes. Clock, RandomGenerator et Sleeper sont injectés : un cycle complet s'exécute instantanément et de façon reproductible.

**28. À quoi sert checkInvariants() ?**  
Énonce les invariants de sûreté dans le code (fourchette à un seul détenteur, paire détenue en entier ou pas du tout, jeton détenu XOR en transit) et sert d'oracle aux tests.


## Exclusion mutuelle distribuée

**29. Pourquoi ce verrou ne vaut-il que dans une seule JVM ?**  
ReentrantLock/synchronized protègent la mémoire d'un processus. Deux répliques du superviseur ont chacune leur table et leur verrou : la fourchette 1 est libre pour les deux (PairCourseConcurrencyTest, deux répliques).

**30. Qu'est-ce qu'un point unique de défaillance ?**  
Le superviseur : s'il tombe plus personne ne mange ; c'est aussi un goulot. Le protocole à jetons n'a pas de superviseur.

**31. Pourquoi diffuser les demandes à tous ?**  
Le demandeur ne sait pas où est le jeton. C'est le prix de l'absence d'annuaire : 2(N−1) messages par repas pour les REQUEST.

**32. Comparez avec Ricart-Agrawala.**  
RA : diffusion horodatée + N−1 réponses (permissions). Nous reprenons l'horodatage de Lamport et la priorité (ts,id), mais avec des jetons : pas d'attente de permissions de tous.

**33. Comparez avec Suzuki-Kasami.**  
SK : un jeton unique, REQUEST(i, sn) diffusé, jeton porteur de LN[] et d'une file. Nous : un jeton par fourchette, lastServed ≈ LN[], file reconstruite depuis les demandes mémorisées.

**34. Comparez avec Chandy-Misra.**  
CM : fourchettes propres/sales entre voisins, graphe de priorité acyclique. Nous : paires quelconques, anti-interblocage par ordre global des ressources.

**35. Pourquoi les jetons sont-ils numérotés par version ?**  
Détecter doublons et messages périmés : un jeton de version ≤ à la plus grande vue est ignoré. La version croît de 1 à chaque transfert.

**36. Que se passe-t-il si l'ACK d'un transfert de jeton est perdu ?**  
L'émetteur garde le jeton « en transit » et le renvoie (même msgId, même version). Le récepteur reconnaît le doublon (version ≤ vue), l'ignore et répond 2xx : l'émetteur efface alors le transit.

**37. Et si le récepteur tombe avec le jeton ?**  
Le jeton est perdu : perte de vivacité (demandeurs bloqués), pas de sûreté. Détection par timeout ; régénération sûre impossible sans consensus (risque de deux jetons). Pont vers ZooKeeper.

**38. Pourquoi la régénération d'un jeton exige-t-elle un consensus ?**  
Si on régénère un jeton alors que l'ancien est seulement lent (pas mort), il y en a deux : violation d'exclusion mutuelle. Distinguer mort et lent est impossible en asynchrone : il faut s'accorder (leader, époque).

**39. Pourquoi la réponse HTTP 2xx suffit-elle comme ACK ?**  
Elle signifie « reçu et enfilé dans l'acteur ». Limite : un crash entre l'ACK et le traitement perd le jeton.

**40. Comment garantit-on le traitement effectivement unique ?**  
Livraison au moins une fois (retransmissions) + déduplication par msgId déterministe/version = effet unique.

**41. Que contient lastServed et pourquoi voyage-t-il avec le jeton ?**  
Le dernier ts servi par demandeur pour cette fourchette ; il permet à n'importe quel détenteur de jeter les demandes périmées sans les avoir toutes oubliées.

**42. À quoi sert le message RELEASE ?**  
Libérer la mémoire des demandes servies (pending) chez tous ; il n'est pas nécessaire à la sûreté (lastServed suffit) mais borne l'état.

**43. Pourquoi un philosophe ne cède-t-il jamais son premier jeton ?**  
Le jeton Ta est verrouillé pendant l'attente de Tb. Combiné à l'acquisition ordonnée, cela évite le va-et-vient du wound-wait et simplifie la preuve.

**44. Complexité en messages par repas ?**  
≈ 3(N−1)+2 : deux diffusions REQUEST, une RELEASE, au plus deux TOKEN. 14 pour N=5 ; mesuré 14,3.

**45. Que fait la stratégie least-contended et pourquoi ?**  
Choisit les deux fourchettes ayant le moins de demandes mémorisées localement : répartit la charge. Heuristique : la correction n'en dépend pas.

**46. Que se passe-t-il pendant une partition réseau ?**  
Sûreté préservée (aucun jeton n'est copié), vivacité suspendue pour les demandes qui traversent la partition ; reprise à la réparation.


## Interblocage (Coffman), famine, équité

**47. Quelles sont les 4 conditions de Coffman ?**  
Exclusion mutuelle, détention et attente, absence de préemption, attente circulaire. Il faut les 4 ; en casser une suffit.

**48. Quelle condition la paire atomique casse-t-elle ?**  
Détention et attente : on ne tient jamais une fourchette en attendant l'autre.

**49. Pourquoi l'ordre croissant d'acquisition empêche-t-il l'interblocage ?**  
On n'attend Tb qu'en détenant Ta avec a<b : les arêtes du graphe d'attente vont vers des indices strictement croissants, donc aucun cycle. Casse l'attente circulaire (hiérarchie de Dijkstra).

**50. Un cycle dans le graphe d'attente est-il nécessaire et suffisant ?**  
Avec une instance par ressource, oui : cycle = interblocage. Le moniteur n'alerte qu'un cycle vu à deux calculs consécutifs (évite les faux positifs transitoires).

**51. Quelles sont les limites de la détection d'interblocage du moniteur ?**  
Elle dépend d'événements observés avec retard et de l'horloge physique ; un cycle transitoire peut apparaître, une perte d'événement peut masquer un cycle.

**52. Différence entre interblocage et famine ?**  
Interblocage : plus personne ne progresse. Famine : certains progressent, un autre n'est jamais servi. L'un est global, l'autre individuel.

**53. Pourquoi la famine reste-t-elle possible avec le verrou simple ?**  
Rien n'oblige à servir un philosophe refusé depuis longtemps : deux voisins peuvent alterner et en doubler un troisième. FairForkTable garde le refusé en file FIFO.

**54. Comment mesure-t-on l'équité ?**  
Indice de Jain J = (Σx)² / (n·Σx²) ∈ [1/n, 1] sur les repas par philosophe ; 1 = parfaitement équitable. Plus attente moyenne et maximale.

**55. Quelle est la différence entre équité faible et forte ?**  
Faible : une demande continuellement possible finit servie. Forte : une demande possible infiniment souvent finit servie. Nous visons l'attente bornée via l'ordre (ts,id).

**56. Pourquoi FairForkTable oublie-t-il les attendants silencieux ?**  
Un philosophe en panne dans la file bloquerait les autres : on l'oublie après waiter-ttl-ms (horloge injectée dans les tests).

**57. Qu'est-ce que l'inversion de priorité ?**  
Un processus prioritaire attend une ressource détenue par un moins prioritaire. Ici : priorité (ts,id) ; un jeton verrouillé n'est pas cédé même à une demande plus ancienne (compromis assumé).

**58. Un philosophe lent peut-il affamer les autres ?**  
Il retient ses jetons plus longtemps (repas lent) mais pas indéfiniment ; la latence injectée ralentit sans casser. Un philosophe en pause continue de relayer.


## Notre protocole à jetons

**59. Pourquoi une fonction pure (état, entrée) → (état, effets) ?**  
Testabilité totale : chaque règle se teste en isolation et des exécutions entières se rejouent sur un réseau simulé (pertes, doublons, désordre) avec invariants vérifiés à chaque pas.

**60. Comment la sûreté est-elle argumentée ?**  
L'émetteur retire le jeton de son état avant l'envoi ; un récepteur n'accepte que version > vue ; manger exige les deux jetons verrouillés. Deux mangeurs d'une fourchette impliqueraient deux détenteurs du même jeton, ce qui contredit I1.

**61. Pourquoi la vivacité n'est-elle pas prouvée complètement ?**  
Elle dépend d'hypothèses (réseau finalement fiable, repas finis). Esquisse rigoureuse, pas preuve formelle ; TLA+ serait nécessaire.

**62. Pourquoi retirer le jeton avant d'envoyer ?**  
Sinon, entre l'envoi et la mise à jour locale, deux nœuds pourraient croire le détenir (crash ou rafale de messages).

**63. Que fait Timeout ?**  
Rediffuse la demande courante (même ts/seq/msgId) et renvoie les jetons non acquittés (même version) : opérations idempotentes.

**64. Comment le moteur reste-t-il correct avec des demandes concurrentes ?**  
Chaque nœud mémorise toutes les demandes ; le détenteur choisit le min (ts,id) : le résultat ne dépend pas de l'ordre d'arrivée mais seulement de l'ordre total des priorités.

**65. Pourquoi un moteur mono-thread (acteur) et des envois sur threads virtuels ?**  
Le moteur ne doit jamais attendre le réseau ; les envois lents ou en retry (Resilience4j) ne bloquent pas le traitement des messages.

**66. Pourquoi Resilience4j (retry exponentiel + gigue) ?**  
Éviter les tempêtes de retry synchronisées entre pairs ; borne les tentatives. Au-delà, la retransmission périodique du nœud reprend la main.

**67. Que montre le test « Limite » ?**  
Un nœud tombé avec un jeton fait perdre la vivacité mais jamais la sûreté : limite nommée et documentée, pas masquée.

**68. Pourquoi ts = max(local, externe) + 1 dans Hunger ?**  
Garantit ts ≥ 1 et strictement supérieur à tout ce que le nœud a vu (même quand l'horloge externe vaut 0, un ts de 0 était pris pour « déjà servi »). Bogue réel trouvé par un test.

**69. Pourquoi la stratégie d'attribution est-elle incluse dans la demande ?**  
Les autres nœuds doivent savoir quels jetons le demandeur convoite pour mémoriser la demande et décider qui sert qui.

**70. Pourquoi N−1 messages et pas O(log N) ?**  
Aucun annuaire des détenteurs : diffusion. Un annuaire ou un arbre (Raymond) réduirait le coût au prix de structure à maintenir.

**71. Pourquoi le protocole reste-t-il en HTTP et pas Kafka ?**  
Contrainte du sujet et échange synchrone avec accusé (2xx). Kafka sert au découplage (événements, tâches du graphe).

**72. Que se passe-t-il si un nœud redémarre ?**  
Son état est en mémoire : il perd ses jetons détenus et ses demandes. Sûreté intacte pour les jetons des autres, mais ses jetons sont perdus : limite connue (persistance + consensus nécessaires).


## ZooKeeper, Curator, consensus, verrous distribués

**73. Comment InterProcessMutex fonctionne-t-il ?**  
Chaque tentative crée un znode éphémère séquentiel sous /diner/forks/k ; le plus petit numéro détient le verrou ; les autres surveillent uniquement leur prédécesseur.

**74. Qu'est-ce que l'effet de troupeau et comment l'évite-t-on ?**  
Si tous surveillent la même clé, une libération réveille tout le monde. Ici chacun surveille son prédécesseur : un seul réveil, FIFO donc équité.

**75. Pourquoi un znode éphémère ?**  
Il est lié à la session : si le client tombe, la session expire et ZooKeeper supprime le znode : verrou libéré automatiquement. C'est la différence majeure avec les étapes 2 et 4.

**76. Qu'est-ce que ZAB ?**  
ZooKeeper Atomic Broadcast : un leader ordonne les écritures, validées à la majorité (quorum) ; élection si le leader tombe. Garantit un ordre total des mises à jour.

**77. Pourquoi 3 nœuds et quorum 2f+1 ?**  
Tolérer f pannes demande 2f+1 nœuds : une majorité reste toujours joignable. 3 nœuds tolèrent 1 panne.

**78. Que se passe-t-il à l'arrêt du leader ZooKeeper ?**  
Élection d'un nouveau leader parmi les suiveurs ; les clients se reconnectent ; vérifié : les repas continuent (329 → 429 en 25 s).

**79. Quel est le piège de la session expirée pendant le repas ?**  
Le philosophe croit détenir un verrou déjà perdu : un autre peut le prendre. Détection par ConnectionStateListener (SUSPENDED/LOST).

**80. Qu'est-ce qu'un fencing token ?**  
Numéro croissant attaché à chaque attribution du verrou ; la ressource protégée refuse un jeton plus petit que le dernier vu : un ancien détenteur (zombie) est rejeté. Ici : numéro séquentiel du znode.

**81. Pourquoi acquérir dans l'ordre croissant avec ZooKeeper aussi ?**  
Même théorème : l'ordre total des ressources empêche l'attente circulaire. Sans lui, deux philosophes tenant chacun un verrou en attendant l'autre s'interbloqueraient aussi.

**82. InterProcessMultiLock vs ordre croissant ?**  
MultiLock acquiert tout ou relâche tout (pas d'attente partielle prolongée) mais l'ordre est celui de la liste ; nous comparons les deux modes.

**83. Pourquoi le timeout + backoff sur l'acquisition ?**  
Ne pas rester bloqué ; libérer a si b est indisponible ; la gigue évite la synchronisation des réessais.

**84. Pourquoi Kafka n'utilise-t-il plus ZooKeeper ?**  
Mode KRaft : consensus Raft intégré, métadonnées dans un topic interne : un système de moins à exploiter, démarrage et scalabilité meilleurs.

**85. ZooKeeper est-il toujours sûr ?**  
La sûreté du verrou repose sur la session : GC pause ou partition peuvent faire expirer la session alors que le client croit tenir le verrou. D'où le fencing.

**86. Quand choisir ZooKeeper plutôt que nos jetons ?**  
Production, besoin de détection de panne fiable et de libération automatique, équipe qui exploite déjà ZooKeeper. Jetons : aucune infrastructure, contrainte pédagogique.

**87. Que montre la comparaison mesurée ?**  
336 repas (jetons) contre 298 (ZK) sur 60 s ; attente moyenne 225 ms contre 376 ms ; équité identique (Jain ≈ 0,9995). Une seule exécution : indicatif.


## Tests, limites, vérification formelle

**88. Que prouvent vos tests de concurrence ?**  
Qu'aucune violation n'a été observée sur des milliers d'entrelacements, pas leur absence : « les tests montrent la présence de bogues, pas leur absence ».

**89. Qu'est-ce que l'explosion des entrelacements ?**  
Le nombre d'ordonnancements possibles croît exponentiellement avec les threads/messages ; un test n'en explore qu'une infime partie.

**90. Pourquoi simuler le réseau plutôt que tester en HTTP ?**  
Reproductibilité (graine), vitesse, injection fine de pertes/doublons/désordre et vérification des invariants après chaque pas.

**91. Comment prouver la vivacité par test ?**  
On ne peut qu'observer qu'elle se rétablit dans un horizon fini (Awaitility). Une vraie preuve exige un modèle formel.

**92. Qu'apporterait TLA+ ?**  
Explorer exhaustivement les états (TLC) pour 3 philosophes : invariants de sûreté et propriété de vivacité sous équité faible. Spécification esquissée, non exécutée ici.

**93. Que fait Toxiproxy ?**  
Proxy TCP qui injecte latence, bande passante réduite, coupures : on teste de vrais services HTTP sous fautes réseau, sans modifier le code.

**94. Pourquoi WireMock en plus ?**  
Simule un pair défaillant précis (500, connexion coupée, réponse lente) de façon déterministe pour tester le transport isolé.

**95. Que signifie @Tag("integration") ?**  
Sépare les tests lents : mvn test = unitaires seuls (excludedGroups), mvn verify -Pintegration = tout.

**96. Pourquoi des tests nommés « Faille* » qui constatent le défaut ?**  
Documentent exécutablement les défauts du superviseur naïf voulus par le sujet ; seule exception à « ne jamais affaiblir un test ».

**97. Qu'est-ce qu'un test par propriétés ?**  
On énonce une propriété (BFS parallèle = BFS séquentiel) et le framework (jqwik) génère 200 graphes aléatoires, avec réduction du contre-exemple.

**98. Quel est le niveau de couverture et ses limites ?**  
Voir docs/resultats-tests.md. La couverture mesure les lignes exécutées, pas les entrelacements explorés.

**99. Pourquoi un test flaky est-il grave ?**  
Il détruit la confiance. Deux ont été corrigés : ProtocolNodeUnitTest (vérification times(1) avec deux diffusions) et FailleHashMapTest (thread bloqué).


## Master–Worker, partitionnement, parallélisme

**100. Pourquoi partitionner par sommet source plutôt que par arête ?**  
Le degré sortant est exact localement et la charge est équilibrée par hachage ; le degré entrant utilise des comptes partiels additionnés. Par arêtes : équilibre parfait mais deux paquets partiels pour chaque degré.

**101. Comment évite-t-on le double comptage ?**  
Chaque arête figure dans la liste de son sommet source, donc dans une seule partition. Test : degrés distribués = séquentiels pour 1 à 16 partitions.

**102. Pourquoi hachage plutôt que plages ?**  
En Barabási–Albert les hubs ont de petits indices : des plages mettraient tous les hubs dans une partition.

**103. Qu'est-ce que l'exécution spéculative ?**  
Lancer une copie d'une tâche lente sur un autre worker ; le premier résultat gagne (MapReduce). Réduit l'effet des stragglers au prix de calcul dupliqué.

**104. Pourquoi les résultats doivent-ils être idempotents ?**  
Relances, spéculation et livraison Kafka au moins une fois créent des doublons ; le premier résultat d'un taskId gagne, les autres sont ignorés.

**105. Comment distingue-t-on un worker mort d'un lent ?**  
On ne peut pas : heartbeat + timeout. Un faux positif est sans danger ici grâce à l'idempotence.

**106. Qu'est-ce que la loi d'Amdahl ?**  
S(p) = 1 / ((1−f) + f/p), f = fraction parallélisable : la partie séquentielle borne l'accélération (ici découpage, JSON, agrégation).

**107. Pourquoi la distribution n'est-elle pas rentable pour les degrés ?**  
Le calcul est O(E) trivial (4 ms pour 10⁶ arêtes) ; le coût de sérialisation et de transfert est 10 à 20 fois supérieur. Rentable pour des calculs itératifs lourds ou un graphe trop gros pour une machine.

**108. Comment fonctionne le BFS parallèle par niveaux ?**  
Modèle BSP : à chaque super-étape le master répartit la frontière, les workers renvoient les voisins, le master fusionne et attend la barrière. Super-étapes = distance.

**109. Pourquoi une barrière à chaque niveau ?**  
Pour savoir quels sommets sont au niveau suivant sans ambiguïté ; coût : les niveaux étroits sont dominés par la latence.

**110. Loi de puissance : conséquence ?**  
Quelques hubs de très fort degré créent un déséquilibre de charge et de volume (BA : degré entrant max ≈ 1253 pour 10⁵ sommets).

**111. Pourquoi des workers sans état pour le BFS ?**  
Simplifie la tolérance aux pannes (n'importe quel worker peut reprendre) ; coût : la frontière voyage avec ses listes d'adjacence.


## Spring Boot, Java 25, threads virtuels

**112. Pourquoi Java 25 ?**  
LTS récente ; threads virtuels mûrs (JEP 491), records, sealed interfaces, switch à motifs.

**113. Pourquoi les records et sealed interfaces pour les messages ?**  
Immutabilité, concision, et le compilateur vérifie l'exhaustivité des switch : ajouter un message oblige à le traiter partout.

**114. Pourquoi spring.threads.virtual.enabled ?**  
Les handlers attendent beaucoup (HTTP entre pairs, acquire) : un thread virtuel bloqué coûte peu, plus besoin de dimensionner un pool.

**115. Pourquoi RestClient ?**  
Client HTTP synchrone moderne de Spring ; avec des threads virtuels le style bloquant est efficace et lisible.

**116. Pourquoi Spring Boot 4.1.2 ?**  
Dernière version stable compatible Java 25 vérifiée sur Maven Central (Spring Framework 7, Jackson 3, Tomcat 11).

**117. Que change Jackson 3 ?**  
Packages tools.jackson, java.time natif, configuration par builder immuable.

**118. À quoi sert Actuator ?**  
Endpoints de santé (liveness/readiness) et métriques Prometheus ; servent aux HEALTHCHECK Docker et aux probes Kubernetes.

**119. Qu'est-ce qu'un profil Spring et où est-il utilisé ?**  
Active des beans selon l'environnement : ForkTable (sans-verrou/avec-verrou/équitable), kafka (moniteur, master, workers).

**120. Pourquoi @DirtiesContext dans NodeControllerTest ?**  
Le contexte Spring est partagé entre méthodes ; l'état (jeton cédé) fuit d'un test à l'autre.

**121. Pourquoi plusieurs application.properties posent-ils problème dans etape-06 ?**  
Sur un classpath multi-modules le premier trouvé masque les autres ; on passe des arguments de ligne de commande (précédence maximale).


## Kafka

**122. Pourquoi Kafka garantit-il l'ordre seulement par partition ?**  
Chaque partition est un journal séquentiel indépendant ; plusieurs partitions sont lues en parallèle sans coordination entre elles.

**123. Rôle de la clé de message ?**  
Détermine la partition (hash) : même clé ⇒ même partition ⇒ ordre préservé pour cette clé. Ici clé = philosopherId.

**124. Qu'est-ce qu'un groupe de consommateurs ?**  
Les consommateurs d'un groupe se partagent les partitions (une partition = un consommateur du groupe) : parallélisme et tolérance aux pannes.

**125. Que se passe-t-il quand un worker tombe ?**  
Rééquilibrage : ses partitions sont réattribuées aux autres du groupe après expiration de session ; les tâches non validées sont rejouées.

**126. Pourquoi commit d'offset après traitement ?**  
Livraison au moins une fois : pas de perte si le worker tombe, mais doublons possibles ⇒ idempotence.

**127. At-most-once, at-least-once, exactly-once ?**  
Commit avant traitement : au plus une fois. Après : au moins une fois. Exactly-once : transactions + idempotence côté Kafka ; ici on obtient l'effet unique par idempotence applicative.

**128. Qu'est-ce que KRaft ?**  
Kafka Raft : le contrôleur utilise Raft intégré à la place de ZooKeeper.

**129. Que gagne-t-on à publier les événements via Kafka ?**  
Découplage (le moniteur peut tomber), persistance, rejeu (earliest), consommateurs multiples.

**130. Pourquoi max.block.ms court sur le producteur ?**  
Un philosophe ne doit jamais attendre un Kafka lent : on échoue vite et on compte la perte.

**131. Pourquoi message.max.bytes à 20 Mo ?**  
Les partitions du graphe (CSR) pèsent plusieurs Mo ; la limite par défaut (1 Mo) les rejetterait.


## Docker, Kubernetes, CI/CD, observabilité

**132. Pourquoi un Dockerfile multi-stage ?**  
Image finale petite (JRE), sans JDK ni Maven ni sources ; build reproductible sans JDK local.

**133. Pourquoi un utilisateur non-root ?**  
Réduit l'impact d'une compromission du conteneur.

**134. À quoi sert HEALTHCHECK et depends_on service_healthy ?**  
Ordonne le démarrage selon la santé réelle (pas seulement « conteneur lancé »).

**135. StatefulSet vs Deployment ?**  
StatefulSet : identité réseau stable (philosopher-N), ordre, indice fixe : le pod N détient le jeton N. Deployment : noms aléatoires, interchangeables.

**136. Pourquoi un Service headless ?**  
Pas d'IP virtuelle : le DNS renvoie directement les pods, philosopher-N.philosopher sert à la découverte des pairs.

**137. Liveness vs readiness ?**  
Liveness : redémarrer si bloqué. Readiness : ne pas envoyer de trafic tant que non prêt.

**138. À quoi sert un PodDisruptionBudget ?**  
Limite les arrêts volontaires simultanés (maintenance) : ici au plus un philosophe, car un jeton perdu bloque ses demandeurs.

**139. Pourquoi requests et limits ?**  
Requests : réservation pour l'ordonnancement. Limits : plafond (OOM kill au-delà).

**140. Que fait le pipeline ci.yml ?**  
Build JDK 25 avec cache Maven, tests unitaires + intégration (Testcontainers), JaCoCo en artefact.

**141. Pourquoi des métriques en histogramme pour l'attente ?**  
Permet histogram_quantile (p95/p99) côté Prometheus, impossible avec une simple moyenne.

**142. Pourquoi des logs JSON avec MDC ?**  
Filtrer/agréger par philosopherId et suivre un msgId de bout en bout dans les logs.

**143. Qu'est-ce que Grafana provisionné ?**  
Datasource et dashboard décrits en fichiers montés au démarrage : aucune configuration manuelle, reproductible.

**144. Pourquoi chaos.sh ?**  
Vérifier la résilience observée (retransmissions, attente, rééquilibrage) en tuant des conteneurs au hasard.

**145. Limites de la CI/K8s livrés ?**  
Syntaxe YAML validée, mais ni kind, ni kubectl, ni act n'étaient disponibles : non exécutés (marqué dans PROGRESS).
