# TP2 : faire communiquer des services en REST

Sujet : [sujet-tp2.pdf](../../tps-springboot-avance/tp2-rest/sujet-tp2.pdf). Code : `tps-springboot-avance/tp2-rest`.

## Lancer
```bash
make tp2                                  # produit-service (8080) et client-service (8081)
curl localhost:8081/client/produit/1
make down

make tp2-philo                            # philosophes avec superviseur
make tp2-philo-naif                       # sans superviseur, ordre naïf
make tp2-philo-ordonne                    # sans superviseur, ordre des numéros
make down
```

## Les notions
- **REST** : on désigne une chose par une adresse (`/produits/1`) et on agit avec des verbes : `GET` pour lire, `POST` pour créer.
- **JSON** : le format texte des données échangées.
- Un service peut être **serveur** pour l'utilisateur et **client** d'un autre service.

## Réponses aux questions

### 0.1 Le service produit
Le contrôleur est `ProduitController` ; sa méthode `GET /produits/{id}` cherche le produit par son identifiant. Test : `curl localhost:8080/produits/1`.

### 0.4 La communication
1. **Qui reçoit la requête ?** `client-service`.
2. **Qui fournit les informations ?** `produit-service`.
3. **Combien de requêtes HTTP ?** Deux : utilisateur → client-service, puis client-service → produit-service.
4. **Client et serveur ?** Dans la première requête, l'utilisateur (navigateur, curl) est le client et client-service le serveur. Dans la seconde, client-service est le client et produit-service le serveur.
5. **Si produit-service est arrêté ?** La connexion est refusée et client-service renvoie une erreur 500. La panne se propage.

### 0.5 Créer un produit
1. **Annotation pour POST :** `@PostMapping`.
2. **Annotation pour le JSON reçu :** `@RequestBody`.
3. **GET ou POST ?** `GET` lit sans rien modifier et peut être répété sans effet. `POST` envoie des données dans le corps de la requête pour créer ; le répéter peut créer plusieurs fois.

## Partie 2 : les philosophes

### Avec superviseur
Cinq services philosophes et un superviseur, en REST. Chaque philosophe affiche « réfléchir », « attendre », « manger », « fin », puis s'arrête. Le superviseur accorde les deux fourchettes d'un coup et, quand tous ont fini, affiche l'ordre dans lequel ils ont été servis.

### Sans superviseur
Chaque philosophe garde une fourchette et la prête à son voisin : les voisins communiquent directement.

### Discussion : interblocage et famine
**Interblocage** : chacun tient une fourchette et attend celle du voisin ; plus personne n'avance. Il demande quatre conditions à la fois : usage exclusif, on garde en attendant, on ne peut rien retirer, les attentes forment un cercle. En mode *naïf* il peut se produire ; un délai maximal permet d'en sortir (on rend sa fourchette et on réessaie après une pause au hasard). En mode *ordonné*, chacun prend d'abord le plus petit numéro : le cercle est impossible.

**Famine** : un philosophe n'est jamais servi parce que ses voisins passent toujours avant. On l'évite avec une file d'attente dans l'ordre d'arrivée. La pause au hasard évite que tout le monde réessaie au même instant.
