# Étape 5 : un calcul réparti sur un graphe

## Le but
Un philosophe devient le **chef** (Master) : il découpe un grand travail. Les autres philosophes deviennent des **ouvriers** (Workers) qui le font en parallèle ; le chef rassemble les résultats. Tous continuent de penser et de manger avec les jetons de la section 3.3.

Le travail porte sur un **graphe** : des points reliés par des flèches.
1. Compter, pour chaque point, les flèches qui arrivent et qui partent (le **degré**).
2. Savoir s'il existe un chemin d'un point à un autre (**accessibilité**).

## Lancer
```bash
make etape5     # Master = philosophe 0 : http://localhost:8081
curl -XPOST localhost:8081/api/jobs/degrees -H 'Content-Type: application/json' \
     -d '{"graph":{"generator":"er","n":10000,"m":50000,"seed":1}}'
curl localhost:8081/api/jobs/job-1
make down
```

## Sans make, avec Docker seulement
```bash
docker compose -f etape-5-master-worker/docker-compose.yml up --build
docker compose -p diner down      # tout arrêter
```

## Le découpage
Chaque point appartient à un seul ouvrier (numéro du point modulo le nombre de parts). L'ouvrier reçoit ses points avec les flèches **qui en partent**.

**Pas de double comptage** : chaque flèche est envoyée à un seul ouvrier. Pour les flèches qui arrivent, chaque ouvrier renvoie des comptes partiels et le chef les additionne. Un test compare avec un calcul fait sur une seule machine.

## Les pannes
- Chaque ouvrier signale chaque seconde qu'il est vivant.
- Une tâche sans réponse est relancée sur un autre ouvrier.
- Une tâche trop lente est aussi lancée en double ; le premier résultat gagne.
- Les résultats arrivés en double sont ignorés.

## Le chemin entre deux points
On avance **niveau par niveau** : d'abord les voisins du départ, puis les voisins des voisins, etc. Le chef attend tous les ouvriers avant de passer au niveau suivant.

## Les performances
```bash
make bench
```
Pour un million de flèches, une seule machine calcule en environ 4 ms, la version répartie en 38 à 71 ms. Passer de 1 à 4 ouvriers accélère, à 8 cela ralentit.

**Conclusion honnête : ici la répartition n'est pas rentable.** Le calcul est si rapide que l'envoi des données coûte plus cher. De plus, tout tournait sur la même machine. Répartir devient utile quand le calcul est lourd ou quand les données ne tiennent pas sur une machine. La part du travail qui ne peut pas être faite en parallèle limite toujours le gain (loi d'Amdahl).

![temps](../etape-5-master-worker/bench/time.png)
![accélération](../etape-5-master-worker/bench/speedup.png)

## Nos choix
- **Découper par point et non par bloc de numéros** : dans certains graphes les points très connectés ont des petits numéros et tomberaient tous chez le même ouvrier.
- **Ouvriers sans mémoire** : chaque tâche contient tout ce qu'il faut, donc n'importe quel ouvrier peut la reprendre. En contrepartie on envoie plus de données.

## Où est le code
`etape-5-master-worker/graph-compute` : `JobService` (chef), `WorkerController` (ouvrier), `Partitioner` (découpage). `etape-5-master-worker/philosopher-service` réunit le philosophe et son rôle.
