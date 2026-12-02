# Étape 2 — Superviseur naïf : interblocage, course, famine

## 1. Ce que l'étape fait
Un `supervisor-service` central tient l'état des fourchettes dans une `HashMap` **ordinaire et non synchronisée**. Le philosophe demande « la fourchette gauche est-elle disponible ? », la réclame, attend un délai, puis fait pareil pour la droite. Le superviseur n'effectue **aucun contrôle global** (le sujet l'impose) : il attribue si libre, il libère sur demande. On recense ensuite les failles par des tests `Faille*Test` qui **constatent** le défaut.

## 2. Concept : section critique et atomicité
Une **section critique** est une portion de code qui accède à un état partagé et ne doit pas être exécutée par deux threads à la fois. Le serveur web traite chaque requête sur un thread (ou thread virtuel) : deux requêtes `acquire` s'exécutent **réellement en parallèle** sur la même `HashMap`.

## 3. Les 7 failles, une par une
**1. Interblocage.** Chaque philosophe prend sa gauche (i) puis veut sa droite (i+1 mod N) : cycle P0→P1→…→P4→P0.
Les **4 conditions de Coffman**, toutes réunies :
1. *exclusion mutuelle* : une fourchette, un détenteur ;
2. *détention et attente* : on garde la gauche en attendant la droite ;
3. *pas de préemption* : personne ne peut reprendre une fourchette ;
4. *attente circulaire* : le cycle.
Il suffit d'en casser **une** pour supprimer l'interblocage. Test déterministe : `CyclicBarrier` force « tous ont leur gauche » avant que personne ne demande sa droite. Le moniteur le détecte par **cycle dans le graphe d'attente** (arête P→Q : P attend une fourchette que Q détient). Avec une instance par ressource, cycle = interblocage (nécessaire et suffisant). Il n'alerte que si le cycle est identique à deux calculs consécutifs (évite un faux positif transitoire).

**2. TOCTOU (time-of-check to time-of-use).** `acquire` fait `if (libre) { …; put }` : entre la vérification et l'écriture un autre thread passe. Plusieurs reçoivent « attribuée » : **violation de l'exclusion mutuelle**. `race-window-ms` élargit la fenêtre pour rendre la course reproductible ; test : `CountDownLatch` comme porte de départ, plusieurs répétitions.

**3. Libération par un non-détenteur.** `release` ignore qui libère : P0 peut libérer la fourchette de P3 puis la prendre (vol).

**4. Famine.** Aucune file d'attente : une demande refusée est oubliée. Un philosophe rapide qui libère puis redemande double toujours un lent qui interroge entre-temps. Test : 1000 tours, le lent n'obtient jamais la fourchette.

**5. Panne d'un détenteur.** Aucun bail (lease) : si P2 tombe en tenant une fourchette, elle est perdue pour toujours.

**6. Point unique de défaillance et goulot.** Un seul service ; s'il tombe plus personne ne mange (le philosophe retente sans fin, `FailleSuperviseurInjoignableTest`).

**7. `HashMap` non thread-safe et modèle mémoire.**
- Atomicité : le redimensionnement concurrent peut perdre des écritures, voire créer une boucle (un test a bloqué la JVM).
- Visibilité : sans relation **happens-before** (verrou, `volatile`, `ConcurrentHashMap`, `start/join`), rien ne garantit qu'un thread voie l'écriture d'un autre.
- **Pourquoi ça ne se manifeste pas à chaque exécution** : le modèle mémoire ne *garantit* pas la visibilité mais ne l'*interdit* pas ; le résultat dépend de l'entrelacement, du JIT et du nombre de cœurs. Le test tente 50 fois, constate si possible, sinon est ignoré (`assumeTrue`). Un test vert ne prouve pas l'absence de bogue.

## 4. Pourquoi tester avec des barrières et pas des `sleep`
`Thread.sleep` rend le test fragile et lent. `CyclicBarrier` et `CountDownLatch` créent l'entrelacement voulu de façon déterministe.

## 5. Piège rencontré
Le test d'interblocage échouait parfois… à cause de la `HashMap` elle-même (les 5 écritures « gauche » simultanées se perdaient). Les 5 gauches sont désormais prises séquentiellement dans le test : on constate l'interblocage, pas une autre faille.

## 6. Démo (`make demo-interblocage`)
Délai de 1,5 s entre les deux fourchettes, réflexion courte : tous finissent par tenir leur gauche. L'alerte **DEADLOCK** et le cycle apparaissent. La démo Docker est **probabiliste** (les JVM démarrent avec des secondes d'écart) ; le test unitaire est déterministe.

## 7. Tableau faille → correction
Interblocage → étape 3 (paire atomique) · TOCTOU → étape 3 (verrou) · vol → étape 4 (le jeton prouve la possession) · famine → étapes 3/5 (FIFO) · panne → étape 5 (znode éphémère) · SPOF → étape 4 (aucun superviseur).
