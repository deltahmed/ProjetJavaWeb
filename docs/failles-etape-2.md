# Failles du superviseur naïf (étape 2)

Le sujet impose un superviseur sans contrôle global de cohérence. Chaque faille ci-dessous est **constatée par un test** (assertions qui vérifient que le défaut se produit).

| # | Faille | Cause | Coffman / propriété violée | Test qui la montre | Démo | Corrigée à |
|---|---|---|---|---|---|---|
| 1 | **Interblocage** | Chaque philosophe tient sa gauche en attendant sa droite | Les 4 conditions : exclusion mutuelle, détention et attente, pas de préemption, attente circulaire. **Vivacité** | `FailleInterblocageTest` (barrière : tous ont leur gauche) ; `DeadlockIT` (détection par le moniteur) | `make demo-interblocage` | Étape 3 (paire atomique : casse « détention et attente »), étape 5 (ordre total) |
| 2 | **TOCTOU** | « Vérifier puis écrire » non atomique | Exclusion mutuelle. **Sûreté** | `FailleCourseTest.plusieursPhilosophesObtiennentLaMemeFourchette` (porte de départ, 5 répétitions) | `make etape3-sans-verrou` | Étape 3 (verrou) |
| 3 | **Libération par un non-détenteur** | `release` ignore `philosopherId` | Intégrité / sûreté | `FailleCourseTest.unNonDetenteur…` | `curl -XPOST …/release` avec un autre id | Étape 4 (le jeton prouve la possession) |
| 4 | **Famine** | Aucune file d'attente : une demande refusée est oubliée | Équité / vivacité | `FailleFamineTest` (1000 tours, le lent n'obtient jamais) | Dashboard : repas inégaux, indice de Jain | Étape 3 (verrou équitable + FIFO), étape 5 (znodes séquentiels) |
| 5 | **Fourchette perdue si le détenteur tombe** | Ni bail (lease) ni délai de garde | Vivacité, tolérance aux pannes | `FailleCourseTest.uneFourchetteDunPhilosopheEnPanne…` | `docker stop` d'un philosophe qui mange | Étape 5 (znode éphémère lié à la session) |
| 6 | **Superviseur = point unique de défaillance et goulot** | Un seul service, tout passe par lui | Disponibilité, passage à l'échelle | `FailleSuperviseurInjoignableTest` | `docker stop` du superviseur | Étape 4 (aucun superviseur) |
| 7 | **`HashMap` non thread-safe** | Plusieurs threads Tomcat/virtuels écrivent sans synchronisation ; aucun *happens-before* | Atomicité et visibilité (modèle mémoire Java). **Sûreté** | `FailleHashMapTest` (écritures perdues ; ignoré si non observé) | Comportement erratique en charge | Étape 3 |

## Pourquoi la faille 7 peut ne pas se manifester à chaque exécution
Le modèle mémoire Java ne *garantit* pas que les écritures d'un thread soient visibles d'un autre sans synchronisation ; il ne garantit pas non plus leur invisibilité. Sur x86 avec peu de cœurs, un `HashMap` partagé « marche » souvent. Le résultat dépend de l'entrelacement, du JIT et du nombre de cœurs. **Un test qui ne trouve pas la faille ne prouve rien** : d'où le `assumeTrue` du test, qui s'ignore explicitement quand elle n'est pas observée.

## Remarque observée en démonstration
Dans Docker, les conteneurs démarrent avec quelques secondes d'écart : un philosophe peut finir un repas avant que le dernier n'ait démarré, ce qui retarde l'interblocage. La variante `interblocage` allonge donc le délai entre les deux fourchettes (1,5 s). L'interblocage est probabiliste, jamais garanti à une seconde près ; le test `FailleInterblocageTest`, lui, est déterministe.
