# Étape 3 — Section critique : paire atomique et verrou

## 1. Ce que l'étape fait
Le philosophe demande **ses deux fourchettes en une seule requête** (`POST /api/forks/acquire-pair`). Le superviseur réserve la paire ou refuse (200 / 409). Trois implémentations de `ForkTable`, choisies par **profil Spring** :
- `sans-verrou` : une seule requête mais vérifier + réserver non atomiques ;
- `avec-verrou` : section critique protégée par `ReentrantLock` ;
- `avec-verrou-equitable` : verrou équitable + file FIFO.

## 2. Pourquoi la paire atomique supprime l'interblocage
On ne tient jamais une fourchette en attendant l'autre : la condition de Coffman **« détention et attente »** est cassée. Plus de cycle possible, quel que soit l'entrelacement.

## 3. Pourquoi la course existe quand même
Même avec une seule requête, deux requêtes de philosophes voisins (P0 veut {0,1}, P1 veut {1,2}) s'exécutent en parallèle. Sans exclusion : P0 voit F1 libre, P1 voit F1 libre, les deux réservent. `UnsafeForkTable` le montre ; le moniteur affiche l'alerte **SAFETY** « Fourchette 1 utilisée par P0 et P1 ».

## 4. Comparaison des mécanismes d'exclusion
**`synchronized`** : simple, libération automatique ; pas de délai, pas d'équité, non interruptible en attente. Depuis Java 24 (JEP 491) il n'« épingle » plus le thread porteur d'un thread virtuel.

**`ReentrantLock`** (choisi) :
- `tryLock(timeout)` : un thread ne reste pas bloqué indéfiniment ; en cas d'échec la requête est refusée ;
- option d'équité `new ReentrantLock(true)` : acquisition dans l'ordre d'arrivée ;
- `unlock()` obligatoire dans un `finally`.
Le verrou crée aussi une relation **happens-before** (visibilité mémoire) entre `unlock` et le `lock` suivant.

**CAS fourchette par fourchette** : non bloquant et atomique sur UNE variable. **Deux CAS séparés ne rendent pas la paire atomique** : P0 gagne le CAS sur F0 puis perd celui sur F1 ; entre-temps F0 est occupée à tort et il faut la défaire (faux refus, état intermédiaire visible). Il faudrait un CAS sur un état unique (ex. bitmap des N fourchettes dans un `AtomicLong`).

## 5. L'équité : pourquoi le verrou simple ne suffit pas
Le verrou garantit l'exclusion, pas que tout le monde passe. P0 et P2 peuvent alterner et doubler P1 indéfiniment (**famine**). `FairForkTable` :
- verrou équitable (ordre d'arrivée des *threads*) ;
- **file FIFO des philosophes** : un philosophe refusé garde sa place ; un autre n'est servi que si aucun philosophe arrivé avant lui ne partage une de ses fourchettes ;
- les attendants silencieux (en panne) sont oubliés après un délai (horloge injectée, donc testable sans attente).
Conséquence : la variante équitable est **plus prudente** que le verrou simple (elle peut refuser une paire libre pour respecter la file).

## 6. Limite fondamentale : un verrou ne vaut que dans une JVM
Deux répliques du superviseur = deux tables = deux verrous indépendants. La fourchette 1 est « libre » pour les deux (`PairCourseConcurrencyTest`, test des deux répliques). Un verrou local protège la mémoire d'un processus, pas un état réparti. D'où les étapes 4 (aucun superviseur) et 5 (verrou *distribué*).

## 7. Invariant dans le code
`ForkTable.checkInvariants()` : une fourchette a au plus un détenteur et **la paire d'un philosophe est détenue en entier ou pas du tout**. Un écrasement par la course le casse.

## 8. Tests
- Contrat commun aux 3 tables (`ForkTableContractTest`).
- **Concurrence** : 200 threads (40 par philosophe) derrière une porte de départ ; sans verrou la violation apparaît 20 fois sur 20 ; avec verrou 0 sur 200 ; équitable 0 sur 50.
- `FairForkTableTest` : FIFO avec horloge simulée.
Mesuré en Docker : sans verrou alertes de sûreté ; avec verrou aucune alerte, Jain ≈ 0,999.
