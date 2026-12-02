# Performances du Master-Worker (étape 7)

Mesures : `make bench` (`scripts/bench.sh`), calcul des degrés, 1 échauffement + 3 mesures, médiane. Machine : 14 threads logiques ; **master et workers dans une seule JVM** (vrai HTTP en loopback, sérialisation JSON incluse). Graphes : Erdős–Rényi (ER) et Barabási–Albert (BA), 10⁴ / 10⁵ / 10⁶ arêtes. Fichiers : `etape-07-master-worker/bench/results.csv`, `time.png`, `speedup.png`, `efficiency.png`.

| Arêtes | Séquentiel | 1 worker | 2 | 4 | 8 |
|---|---|---|---|---|---|
| ER 10⁴ | < 1 ms | 12 ms | 10 | 6 | 10 |
| ER 10⁵ | < 1 ms | 15 ms | 8 | 9 | 13 |
| ER 10⁶ | 4 ms | 71 ms | 47 | 38 | 48 |
| BA 10⁶ | 1 ms | 54 ms | 43 | 37 | 43 |

## Lecture honnête : la distribution n'est **jamais rentable** ici
- Le calcul des degrés est en O(E) avec une constante minuscule : 4 ms séquentiel pour 10⁶ arêtes. Le coût de la distribution (découpage CSR, sérialisation JSON de ~7 Mo, transfert HTTP, désérialisation, agrégation) est **10 à 20 fois supérieur** au calcul.
- **Loi d'Amdahl** : `S(p) = 1 / ((1−f) + f/p)`. La partie séquentielle (génération/découpage/agrégation au master, JSON) domine ; l'accélération plafonne vers ×1,5–1,9 à 4 workers (71 → 38 ms), puis **régresse à 8 workers** (48 ms) : plus de tâches, plus de coordination, et 8 workers + master se partagent les mêmes cœurs.
- **Coût réseau/sérialisation** : proportionnel au nombre d'arêtes envoyées, pas au calcul. Un format binaire (Protobuf) ou des partitions résidentes chez les workers réduiraient ce coût.
- **Déséquilibre de charge** : en BA, les hubs ont un degré entrant de milliers. Le partitionnement par hachage répartit les sommets (donc les listes sortantes, de degré presque constant 3) mais le travail d'agrégation du degré entrant des hubs reste concentré au master. En ER, la charge est naturellement équilibrée.
- **Seuil de rentabilité** : la distribution devient rentable quand le calcul par arête dépasse nettement le coût de transfert par arête (analyses itératives type PageRank, plus courts chemins pondérés, algorithmes quadratiques), ou quand le graphe ne tient pas en mémoire d'une machine. Pour des degrés simples, un seul thread gagne.
- Limites des mesures : une seule machine (pas de vrai réseau), variance de quelques ms, JIT.

## BFS parallèle (accessibilité)
Super-étapes = distance(s,t) : sur ER 50 000 sommets / 200 000 arêtes, `0 → 777` : 9 super-étapes, 46 tâches, 91 ms. Chaque super-étape impose une **barrière** (tous les workers terminent avant le niveau suivant) : les niveaux étroits sont dominés par la latence. Les workers étant sans état (la partition de la frontière voyage avec la tâche), le volume transféré est proportionnel aux arêtes de la frontière : un BFS à partitions résidentes enverrait seulement des identifiants de sommets. BFS bidirectionnel (bonus) : non fait.
