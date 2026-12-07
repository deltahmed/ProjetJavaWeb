# TP4 : l'annuaire de services Eureka

Sujet : [sujet-tp4.pdf](../../tps-springboot-avance/tp4-eureka/sujet-tp4.pdf). Code : `tps-springboot-avance/tp4-eureka`.

## Lancer
```bash
make tp4                       # annuaire : http://localhost:8761
curl localhost:8080/service-instances/a-bootiful-client
make down
```
Les deux instances apparaissent après une trentaine de secondes.

## Le problème
Écrire l'adresse d'un service dans le code ne tient pas quand les services démarrent, s'arrêtent et changent d'adresse.

## La solution
Un **annuaire** : chaque service s'y inscrit avec son nom, puis les autres le cherchent par ce nom.
- **Serveur Eureka** (`@EnableEurekaServer`) : l'annuaire.
- **Client Eureka** : s'inscrit au démarrage, puis signale régulièrement qu'il est vivant. S'il se tait, il est retiré.
- **DiscoveryClient** : permet de demander « où sont les instances de ce service ? ».
- Avec plusieurs instances, on peut répartir les appels entre elles.

## Questions
- **Une deuxième instance ?** Elle s'inscrit sous le même nom avec un autre port.
- **Une instance s'arrête ?** Elle disparaît de l'annuaire après un délai.
- Le message rouge d'Eureka en démonstration est normal : il évite de vider l'annuaire en cas de panne réseau.
