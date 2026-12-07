# Étape 3.3 : sans superviseur, les jetons

## Le but
Supprimer le superviseur. Les philosophes doivent s'organiser entre eux en s'envoyant des messages. C'est le cœur du projet.

## L'idée
Chaque fourchette est représentée par un **jeton unique**. Celui qui a le jeton a le droit d'utiliser la fourchette. Pour manger, un philosophe doit détenir **les deux jetons** dont il a besoin. Au départ, le philosophe numéro *i* détient le jeton *i*.

## Le déroulement
1. J'ai faim : je choisis deux fourchettes et je **préviens tout le monde**, en datant ma demande avec mon compteur de Lamport.
2. Celui qui a le jeton demandé, s'il ne s'en sert pas, me l'envoie. S'il y a plusieurs demandes, la **plus ancienne** gagne (à égalité, le plus petit numéro de philosophe).
3. Je prends d'abord la fourchette de **plus petit numéro**, puis l'autre.
4. Je mange.
5. Je préviens que j'ai fini et je passe mes jetons à ceux qui attendent.

## Les trois messages
| Message | Sens |
|---|---|
| `REQUEST` | « je voudrais cette fourchette » (envoyé à tous) |
| `TOKEN` | « voici le jeton » (envoyé à une seule personne) |
| `RELEASE` | « j'ai fini de manger » (envoyé à tous) |

## Pourquoi ça marche
- **Jamais deux mangeurs sur la même fourchette** : on retire le jeton de chez soi **avant** de l'envoyer, et chaque transfert augmente un numéro de version. Une vieille copie est ignorée.
- **Pas d'interblocage** : tout le monde prend ses fourchettes dans l'ordre croissant des numéros. Les attentes ne peuvent donc pas former un cercle.
- **Pas de famine** : la plus vieille demande passe d'abord, et une nouvelle demande est toujours plus récente que celles déjà connues.

## Quand le réseau se passe mal
Un message peut être perdu, arriver deux fois ou en retard. Chaque philosophe **renvoie** régulièrement ce qui n'a pas eu de réponse, et **reconnaît les doublons** grâce à un identifiant calculé à partir du contenu. La réponse « 200 OK » à un `TOKEN` sert d'accusé de réception.

## Quelles deux fourchettes ?
Le sujet permet de demander deux fourchettes quelconques. Trois règles sont disponibles : `ring` (gauche et droite), `random` (au hasard) et `least-contended` (les deux les moins demandées, par défaut). Le choix change la rapidité, pas la justesse.

## Lancer
```bash
make etape3.3                                          # http://localhost:8080
curl localhost:8081/api/state                        # ce que sait le philosophe 0
curl -XPOST 'localhost:8082/admin/latency?ms=300'    # ralentir le philosophe 1
curl -XPOST 'localhost:8082/admin/drop-rate?p=0.3'   # lui faire perdre 30 % des messages
make down
```

## Sans make, avec Docker seulement
```bash
docker compose -f etape-3.3-protocole-jetons/docker-compose.yml up --build
docker compose -p diner down      # tout arrêter
```

## Nos choix
- **Garder le jeton une fois pris, plutôt que le céder à une demande plus prioritaire.** L'ordre des numéros suffit à éviter le blocage ; le protocole reste simple à expliquer et à vérifier.
- **La logique du protocole est une fonction « pure »** : elle reçoit l'état et un message, et renvoie le nouvel état et les actions à faire. Elle ne touche ni au réseau ni à l'horloge, ce qui permet de la tester entièrement, y compris avec des messages perdus.
- **Un seul fil d'exécution traite les messages d'un philosophe**, un par un. Il n'y a donc aucune donnée à protéger par un verrou.
- **Les envois réseau se font à part**, avec de nouvelles tentatives de plus en plus espacées (Resilience4j).

## Coût
Environ `3(N−1)+2` messages par repas, soit 14 pour 5 philosophes (14,3 mesurés, renvois compris).

## Limites
- **Un philosophe qui tombe pour de bon avec un jeton** : le jeton est perdu et ceux qui en ont besoin attendent pour toujours. On ne peut pas en recréer un sans accord de tous, car on ne distingue pas un philosophe mort d'un philosophe très lent.
- **Un philosophe qui redémarre** : il ne garde rien en mémoire et repart avec son jeton de départ, même s'il l'avait donné à quelqu'un. **Il peut alors exister deux jetons pour la même fourchette.** Le protocole n'est donc garanti que tant qu'aucun philosophe ne redémarre. Le corriger demanderait de sauvegarder l'état sur disque ou de demander aux autres au démarrage.
- La justesse est argumentée et testée, pas démontrée par un outil de preuve.

## Où est le code
`etape-3.3-protocole-jetons/philosopher-service` : `ProtocolEngine` (règles), `ProtocolNode` (exécution), `HttpTransport` (réseau).
