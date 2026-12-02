# TP2 — Communication REST entre micro-services (+ philosophes REST)

**Sujet** : `sujet-tp2.pdf`. **Code** : `produit-service/` (8080), `client-service/` (8081) ; partie 2 : `superviseur-service/`, `philosophe-service/` (version centralisée), `philosophe-distribue/` (version distribuée).

## Lancer
```bash
make tp2                                  # partie 1 : produit-service + client-service
curl localhost:8080/produits/1            # {"id":1,"nom":"Ordinateur","prix":1200.0}
curl localhost:8081/client/produit/1      # même réponse, via client-service
curl -XPOST localhost:8080/produits -H 'Content-Type: application/json' -d '{"id":4,"nom":"Telephone","prix":800}'
docker stop produit-service ; curl -i localhost:8081/client/produit/1   # question 0.4.5
make down

make tp2-philo                            # partie 2 centralisée : superviseur + 5 philosophes
make tp2-philo-naif                       # partie 2 distribuée, ordre naïf (interblocage possible)
make tp2-philo-ordonne                    # partie 2 distribuée, ordre des fourchettes (sans interblocage)
```

## Concepts
**REST** : style d'API sur HTTP où une **ressource** (un produit) est identifiée par une URL (`/produits/1`) et manipulée par des verbes HTTP : GET (lire, sans effet de bord), POST (créer), PUT (remplacer), DELETE (supprimer). Les données sont échangées en **JSON**. Codes de réponse : 200 OK, 201 Created, 404 Not Found, 409 Conflict, 500 erreur serveur.
**Annotations Spring** : `@RestController`, `@RequestMapping`, `@GetMapping`, `@PathVariable` (valeur dans l'URL), `@PostMapping`, `@RequestBody` (corps JSON → objet Java, désérialisé par Jackson).
**record Java** : classe de données immuable (`record Produit(long id, String nom, double prix)`), sérialisée en JSON automatiquement.
**Client HTTP** : `RestTemplate` (synchrone) : `getForObject(url, type)`. Dans `client-service`, le service est à la fois **serveur** (pour l'utilisateur) et **client** (de `produit-service`).
**Couplage synchrone** : si `produit-service` est arrêté, `client-service` échoue (`ResourceAccessException: Connection refused` → HTTP 500) : la panne se **propage**. C'est la motivation des TP 3 (Kafka) et 5 (Resilience4j).
**Configuration externe** : l'URL du produit-service est une propriété (`PRODUIT_URL`) : `localhost:8080` en local, `http://produit-service:8080` en Docker (le nom DNS du conteneur sur le réseau `tpnet`).

## Réponses aux questions (partie 1)
- **0.4** 1. `client-service` reçoit la requête du navigateur. 2. `produit-service` fournit réellement les données. 3. **Deux** requêtes HTTP (utilisateur → client-service, client-service → produit-service). 4. Pour l'utilisateur : client = navigateur/curl, serveur = client-service ; pour le 2e appel : client = client-service, serveur = produit-service. 5. Si `produit-service` est arrêté : `Connection refused`, `client-service` renvoie une erreur 500 (dépendance synchrone).
- **0.5** 1. `@PostMapping`. 2. `@RequestBody`. 3. **GET** lit une ressource (idempotent, sans modification, paramètres dans l'URL, peut être mis en cache) ; **POST** envoie des données dans le corps pour créer/modifier (non idempotent : rejouer crée plusieurs ressources).

## Partie 2 — le dîner des philosophes en REST

### Version centralisée (superviseur)
5 micro-services philosophes (même image, `PHILO_ID=0..4`) + 1 superviseur. Chaque philosophe affiche **réfléchir → attendre → manger → fin** puis se retire (le processus s'arrête). Le superviseur affiche, quand tous ont fini, l'**ordre de service** (ex. `[0, 4, 1, 2, 3]`).
- `POST /demander/{i}` : **bloquant** : le philosophe attend (`wait()`) jusqu'à ce que ses deux fourchettes soient libres, puis le superviseur les réserve **ensemble**.
- `POST /liberer/{i}`, `POST /fin/{i}`.
- Concepts : section critique (`synchronized`), `wait/notifyAll` (attente passive), atomicité **tout-ou-rien** : on ne tient jamais une fourchette en attendant l'autre ⇒ pas d'interblocage (condition de Coffman « détention et attente » cassée).

### Version distribuée (sans superviseur)
Chaque philosophe **héberge sa fourchette** (un `Semaphore(1, fair=true)`) et la prête à ses voisins par REST (`POST /fourchette/prendre`, `/fourchette/rendre`). Il lui faut sa fourchette `i` et celle de son voisin `(i+1)%N`.
- **Mode `naif`** : chacun prend d'abord *sa* fourchette puis celle du voisin. Si tous la prennent en même temps → **cycle d'attente** → **interblocage**. Ici un **timeout** (4 s) permet de le détecter : le philosophe rend sa fourchette et réessaie après un délai **aléatoire**.
- **Mode `ordonne`** : chacun prend d'abord la fourchette de **plus petit numéro** (le philosophe N-1 prend 0 puis N-1). L'ordre total des ressources rend l'attente circulaire impossible (hiérarchie des ressources de Dijkstra).

### Interblocage et famine (discussion)
- **Interblocage** : plus aucun progrès car chacun attend un autre. 4 conditions de **Coffman** : exclusion mutuelle, détention et attente, pas de préemption, attente circulaire. Remèdes : tout-ou-rien (superviseur), ordre des ressources, timeout + retrait (préemption volontaire), limiter à N−1 philosophes à table (sémaphore).
- **Famine** : un philosophe n'est jamais servi (ses voisins mangent tout le temps). Remèdes : files **FIFO** (`Semaphore` équitable), priorité par ancienneté, délais aléatoires. Le timeout+réessai du mode `naif` peut créer un **livelock** (tous réessaient en phase, sans progrès) : d'où le délai *aléatoire*.
- Le projet « dîner des philosophes » du master prolonge exactement cette partie (voir `projet-diner-philosophes/`).
