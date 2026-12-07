# Étape 1 : des philosophes sans contrainte

## Le but
Mettre en place la base : des philosophes qui vivent leur vie, et un service qui les observe. Il n'y a encore aucune fourchette à partager.

## Ce qui se passe
Cinq programmes identiques (les philosophes) répètent sans fin : **penser**, **avoir faim**, **manger**. Les durées sont tirées au hasard. Comme rien n'est partagé, ils peuvent tous manger en même temps.

À chaque changement, le philosophe envoie un message au **moniteur** : `HUNGRY` (j'ai faim), `EATING` (je mange), `DONE` (j'ai fini). Le moniteur garde l'historique et dessine un tableau de bord web.

## Lancer
```bash
make etape1        # puis ouvrir http://localhost:8080
make down
```

## Sans make, avec Docker seulement
```bash
docker compose -f etape-1-philosophes-gates/docker-compose.yml up --build
docker compose -p diner down      # tout arrêter
```

## La notion importante : l'horloge de Lamport
Deux ordinateurs n'ont jamais exactement la même heure. On ne peut donc pas se fier à l'heure pour savoir quel événement a eu lieu en premier.

L'horloge de Lamport remplace l'heure par un **compteur** :
- à chaque événement, le programme ajoute 1 à son compteur ;
- il joint ce compteur aux messages qu'il envoie ;
- quand il reçoit un message, il prend le plus grand des deux compteurs, puis ajoute 1.

Ainsi, si un événement A a provoqué un événement B, le numéro de A est forcément plus petit. L'inverse n'est pas vrai : un petit numéro ne prouve pas qu'un événement est la cause d'un autre. À cette étape les philosophes ne se parlent pas entre eux, donc comparer les numéros de deux philosophes différents ne veut rien dire.

Une version plus complète, l'**horloge vectorielle** (un compteur par philosophe), permet de savoir si deux événements sont indépendants. Elle sert à analyser les traces.

## Nos choix
- **Le moniteur ne ralentit jamais un philosophe.** L'envoi se fait en arrière-plan, avec une file d'attente limitée. Si le moniteur est en panne, des événements sont perdus (et comptés), mais le philosophe continue. Un outil d'observation ne doit pas perturber ce qu'il observe.
- **`EATING` est envoyé après avoir pris les fourchettes, `DONE` avant de les rendre.** Si le tableau de bord voit deux repas qui se chevauchent sur la même fourchette, c'est donc un vrai conflit.
- **Le hasard et le temps sont fournis au code de l'extérieur.** Les tests peuvent ainsi les remplacer et obtenir toujours le même résultat, sans attendre.
- **Une seule pièce change d'une étape à l'autre** : la façon d'obtenir les fourchettes (`ForkAccess`). La vie du philosophe reste la même.
- **Java 25 et Spring Boot 4**, avec des « threads virtuels » : des tâches très légères, adaptées à des services qui passent leur temps à attendre une réponse.

## Où est le code
`commun/commun-core` (philosophe, horloges, envoi des événements), `commun/monitor-service` (moniteur), `etape-1-philosophes-gates`.
