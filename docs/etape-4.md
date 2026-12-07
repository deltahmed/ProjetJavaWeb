# Étape 4 : les tests

## Le but
Vérifier que le système se comporte bien, y compris quand tout arrive en même temps ou que le réseau tombe.

## Lancer
```bash
make test               # tests rapides
make test-integration   # tous les tests (Java 25 et Docker)
```
Dernière exécution complète : **449 tests, aucun échec**. Une grande partie sont des répétitions de tests de concurrence.

## Les niveaux de tests
| Type | Ce qu'on vérifie | Outils |
|---|---|---|
| Unitaire | une règle à la fois | JUnit 5, Mockito |
| Réseau simulé | le protocole avec messages perdus, doublés, mélangés | code du projet |
| Intégration | de vrais services qui se parlent | Spring Boot, ZooKeeper en mémoire |
| Concurrence | beaucoup de demandes au même instant | répétitions |
| Résilience | latence, coupures, erreurs | WireMock, Toxiproxy |
| Analyse de trace | relire l'historique après coup | `TraceAnalyzer` |

## Deux mots à connaître
- **Sûreté** : « rien de mauvais n'arrive » (jamais deux mangeurs sur une fourchette). Une violation se voit dans l'historique.
- **Vivacité** : « quelque chose de bon finit par arriver » (tout philosophe affamé mange). On peut seulement observer que cela reprend après une panne.

## Ce que les tests ne prouvent pas
Il y a trop d'ordres d'exécution possibles pour tous les essayer. Des tests réussis augmentent la confiance, ils ne prouvent pas l'absence d'erreur. Une preuve demanderait un outil de vérification formelle comme TLA+, que nous n'avons pas utilisé.

Nous testons aussi une **limite** : quand le détenteur d'un jeton meurt, un philosophe reste sans manger, mais aucun conflit n'apparaît.

## Où est le code
Les dossiers `src/test` de chaque étape et `etape-4-tests`.
