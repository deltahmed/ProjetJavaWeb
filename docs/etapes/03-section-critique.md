# Étape 3 — Section critique (§3.1 et §3.2 du sujet)

## Ce qui a été fait
- Le philosophe demande **ses deux fourchettes en une requête** : `POST /api/forks/acquire-pair` (200 : les deux, 409 : aucune) et `release-pair`.
- Interface `ForkTable`, trois implémentations choisies par **profil Spring** :
  - `sans-verrou` : une seule requête, mais « vérifier » puis « réserver » restent séparés (fenêtre de course configurable) ;
  - `avec-verrou` : vérifier + réserver dans une section critique `ReentrantLock` (`tryLock` avec délai) ;
  - `avec-verrou-equitable` : verrou équitable + file FIFO des attendants (avec oubli des attendants disparus).
- `checkInvariants()` : une fourchette a au plus un détenteur et la paire d'un philosophe est détenue **en entier ou pas du tout**.

## Pourquoi le problème existe : le serveur web est parallèle
Tomcat traite chaque requête sur son propre thread (pool de threads, ou **thread virtuel** avec `spring.threads.virtual.enabled=true`). Deux requêtes `acquire-pair` de philosophes voisins s'exécutent donc **réellement en parallèle** sur le même objet `ForkTable`. Les threads virtuels ne changent rien à la correction : ils rendent seulement ces requêtes concurrentes moins coûteuses (donc plus nombreuses). Sans synchronisation, l'entrelacement `P0:vérifier(1) → P1:vérifier(1) → P0:écrire → P1:écrire` accorde la fourchette 1 aux deux.

## Comparaison des mécanismes d'exclusion
| Mécanisme | Atouts | Limites | Ici |
|---|---|---|---|
| `synchronized` | Simple, libération automatique. Depuis Java 24 (JEP 491), n'épingle plus le thread porteur d'un thread virtuel | Ni délai, ni `tryLock`, ni équité, non interruptible en attente | Suffirait en correction, mais moins pédagogique |
| `ReentrantLock` | `tryLock(timeout)`, `lockInterruptibly`, **équité optionnelle**, conditions multiples | Il faut `unlock()` dans un `finally` | **Choisi** : délai + équité |
| CAS (`AtomicReference`, `compareAndSet`) fourchette par fourchette | Sans verrou, non bloquant | **Deux CAS séparés ne rendent pas la paire atomique** : P0 gagne le CAS sur F0 puis perd celui sur F1, il doit défaire F0 ; entre-temps un voisin a vu F0 occupée à tort (faux refus) ou, pire, un état intermédiaire est observable. Il faudrait un CAS sur un état unique (ex. bitmap de N fourchettes dans un `AtomicLong`) | Écarté, voir ci-dessus |

## Ce que l'atomicité de la paire change
- **Interblocage supprimé** : on ne tient jamais une fourchette en attendant l'autre. La condition de Coffman « détention et attente » est cassée (il suffit d'en casser une).
- **Famine toujours possible** en `avec-verrou` : rien n'oblige à servir un philosophe refusé depuis longtemps ; deux voisins qui alternent peuvent en doubler un troisième indéfiniment. La variante équitable la supprime (le refusé garde sa place en file, un plus récent ne le double plus).
- **Limite fondamentale : un verrou ne vaut que dans une JVM.** Avec deux répliques du superviseur, chacune a sa table et son verrou : la fourchette 1 est « libre » pour les deux. Montré par `PairCourseConcurrencyTest.deuxReplicasAvecVerrou…`. D'où l'étape 4 (pas de superviseur) et l'étape 5 (verrou *distribué*).

## Tests
- `ForkTableContractTest` : contrat commun aux trois tables.
- `FairForkTableTest` : FIFO, horloge injectée (aucun `sleep`).
- `PairCourseConcurrencyTest` (`@Tag("concurrence")`) : 200 threads derrière une porte de départ, répété ; **constate** la violation en `sans-verrou` (20/20), ne la voit **jamais** en `avec-verrou` (200 répétitions) et en équitable (50), invariants vérifiés à chaque fois ; deux répliques.
- `PairVariantsIT` : 5 philosophes + superviseur + moniteur, sans alerte.

## Résultats mesurés en Docker
`sans-verrou` (fenêtre 20 ms) : alertes **SAFETY** « Fourchette 0 utilisée en même temps par P4 et P0 ». `avec-verrou` : aucune alerte, aucun interblocage, indice de Jain ≈ 0,999 sur ~340 repas.

## Pièges
- La variante équitable est *plus prudente* que le verrou simple : elle peut refuser un philosophe dont la paire est libre si un plus ancien attend une des deux fourchettes. Le contrat commun ne peut donc pas exiger « P3 passe ».
- Un attendant en panne bloquerait la file : d'où l'oubli après `waiter-ttl-ms`. Une fourchette *détenue* par un philosophe en panne reste perdue (pas de bail) : étape 5.
