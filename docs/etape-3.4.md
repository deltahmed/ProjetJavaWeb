# Étape 3.4 : la même chose avec ZooKeeper

## Le but
Résoudre le même problème avec un outil spécialisé, puis comparer avec notre protocole.

## ZooKeeper en deux mots
C'est un service qui aide des programmes à se coordonner. On le lance ici en **trois exemplaires** : tant que deux fonctionnent, le service continue. Les écritures passent par un chef élu et doivent être acceptées par la majorité.

## Le verrou
Pour chaque fourchette, un philosophe qui la veut crée un « ticket » numéroté. Le plus petit numéro a la fourchette ; les autres surveillent seulement le ticket juste devant eux. C'est une file d'attente.

Le ticket est **éphémère** : si le philosophe tombe, ZooKeeper le supprime au bout de quelques secondes et la fourchette redevient libre. La bibliothèque **Curator** fournit tout cela prêt à l'emploi.

## Lancer
```bash
make etape3.4
make down
```

## Sans make, avec Docker seulement
```bash
docker compose -f etape-3.4-zookeeper/docker-compose.yml up --build
docker compose -p diner down      # tout arrêter
```

## Le piège
Un philosophe très ralenti peut être cru mort : ZooKeeper libère sa fourchette alors qu'il pense encore l'avoir. Le code détecte la perte de connexion et la signale. Le numéro du ticket (**jeton de clôture**) permettrait à une ressource de refuser un ancien propriétaire ; ici « manger » n'écrit rien, nous nous contentons de l'exposer.

## Comparaison
Mesures indicatives, une exécution d'environ 60 secondes :

| | Nos jetons (étape 3.3) | ZooKeeper (étape 3.4) |
|---|---|---|
| Repas | 336 | 298 |
| Attente moyenne | 225 ms | 376 ms |
| Difficulté à écrire | élevée | faible |
| Serveurs en plus | aucun | trois |
| Philosophe en panne | ses jetons sont perdus | fourchettes libérées automatiquement |

**Notre avis** : pour un vrai système, ZooKeeper (ou un outil équivalent), car il gère les pannes. Notre protocole est utile pour comprendre et quand on ne veut aucun serveur central.

## Nos choix
- Fourchettes prises dans l'ordre croissant, comme à l'étape 3.3, pour éviter l'interblocage.
- Si la deuxième fourchette n'arrive pas à temps, on rend la première et on réessaie un peu plus tard.
- Même règle de choix des fourchettes qu'à l'étape 3.3, pour comparer honnêtement.

## Où est le code
`etape-3.4-zookeeper/philosopher-service` : `ZkForkAccess`.
