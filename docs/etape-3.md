# Étape 3 (sections 3.1 et 3.2) : sans verrou, puis avec verrou

## Le but
Corriger les deux plus gros défauts : l'interblocage et la course.

## Ce qui se passe
Le philosophe demande maintenant **ses deux fourchettes en une seule fois**. Le superviseur répond « les deux » ou « aucune ». Trois versions existent :

| Commande | Version | Résultat |
|---|---|---|
| `make etape3.1` | aucune protection | le tableau de bord signale des conflits |
| `make etape3.2` | verrou | plus de conflit |
| `make etape3.2-equitable` | verrou + file d'attente | plus de conflit, et chacun passe à son tour |

## Sans make, avec Docker seulement
```bash
docker compose -f etape-3-section-critique/3.1-sans-verrou.yml up --build
docker compose -f etape-3-section-critique/docker-compose.yml up --build
docker compose -f etape-3-section-critique/3.2-equitable.yml up --build
docker compose -p diner down      # tout arrêter
```

## Les notions importantes
**Section critique** : un morceau de code qui modifie une donnée partagée et que deux requêtes ne doivent jamais exécuter en même temps. Ici : « vérifier que les fourchettes sont libres, puis les réserver ».

**Verrou** : un « jeton de parole ». Un seul fil d'exécution à la fois peut entrer dans la section critique. Les autres attendent.

**Famine** : le verrou évite les conflits, mais ne garantit pas que tout le monde passe. Deux voisins peuvent se relayer et bloquer indéfiniment celui du milieu. La version équitable mémorise l'ordre d'arrivée et interdit de doubler.

## Nos choix
- **Demander les deux fourchettes d'un coup** : on ne tient jamais une fourchette en attendant l'autre. L'interblocage devient impossible.
- **`ReentrantLock` plutôt que `synchronized`** : il permet d'abandonner après un délai et d'être équitable.
- **Pas deux petites opérations séparées** (une par fourchette) : chacune serait sûre, mais la paire ne le serait pas.
- **Oublier les philosophes silencieux** dans la file d'attente, pour qu'un philosophe en panne ne bloque pas les autres.

## La limite
Un verrou ne protège que la mémoire **d'un seul programme**. Avec deux copies du superviseur, chacune a son propre verrou et sa propre table : les conflits reviennent (un test le montre). C'est ce qui justifie les étapes 3.3 et 5.

## Où est le code
`etape-3-section-critique/supervisor-service` : `UnsafeForkTable`, `LockedForkTable`, `FairForkTable`.
