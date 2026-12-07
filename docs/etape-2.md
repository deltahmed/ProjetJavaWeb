# Étape 2 : le superviseur naïf

## Le but
Ajouter les fourchettes, avec la solution la plus simple possible, pour voir **tout ce qui peut mal se passer**.

## Ce qui se passe
Un service central, le **superviseur**, sait quelle fourchette est prise. Un philosophe demande sa fourchette de gauche, attend la réponse, puis demande celle de droite. Le superviseur ne vérifie rien d'autre, comme le demande le sujet.

## Lancer
```bash
make etape2               # fonctionnement normal
make demo-interblocage    # réglé pour que tout se bloque
make down
```
La démonstration du blocage dépend du hasard et peut prendre un moment. Un test automatique le provoque à coup sûr.

## Sans make, avec Docker seulement
```bash
docker compose -f etape-2-superviseur-naif/docker-compose.yml up --build
docker compose -f etape-2-superviseur-naif/interblocage.yml up --build
docker compose -p diner down      # tout arrêter
```

## Les défauts trouvés

| Défaut | En clair | Corrigé à |
|---|---|---|
| **Interblocage** | chacun tient sa fourchette gauche et attend la droite : plus personne n'avance | étape 3 |
| **Course** | deux demandes arrivent en même temps, toutes deux voient « libre », toutes deux prennent la fourchette | étape 3 |
| **Vol** | n'importe qui peut rendre la fourchette d'un autre | étape 3.3 |
| **Famine** | un philosophe lent se fait toujours doubler | étapes 3 et 3.4 |
| **Panne** | un philosophe tombe avec une fourchette : elle est perdue | étape 3.4 |
| **Point unique** | si le superviseur tombe, tout s'arrête | étape 3.3 |
| **Mémoire non protégée** | plusieurs requêtes modifient la même table en même temps : des écritures se perdent | étape 3 |

Chaque défaut a un test (`Faille*Test`) qui réussit quand le défaut se produit.

## La notion importante : les conditions de l'interblocage
Un interblocage n'arrive que si ces quatre conditions sont réunies (conditions de Coffman) :
1. une fourchette n'a qu'un utilisateur à la fois ;
2. on garde ce qu'on a en attendant le reste ;
3. personne ne peut vous retirer votre fourchette ;
4. les attentes forment un cercle.

**Casser une seule condition suffit.** Les étapes suivantes cassent la 2 ou la 4.

Le moniteur détecte le blocage en dessinant « qui attend qui » : si cela forme une boucle, il affiche une alerte.

## Nos choix
- **Garder le défaut volontairement** : le sujet demande une version naïve et la liste de ses failles.
- **Provoquer les problèmes de façon fiable dans les tests** : on oblige tous les fils d'exécution à partir en même temps, au lieu d'espérer que le hasard fasse l'affaire.

Un test qui ne trouve pas un problème de concurrence ne prouve pas qu'il n'existe pas : certains n'apparaissent qu'une fois de temps en temps.

## Où est le code
`etape-2-superviseur-naif` (`NaiveForkTable` est la table non protégée).
