# TP5 : résister aux pannes avec Resilience4j

Sujet : [sujet-tp5.pdf](../../tps-springboot-avance/tp5-resilience4j/sujet-tp5.pdf). Code : `tps-springboot-avance/tp5-resilience4j`.

## Lancer
```bash
make tp5
curl localhost:8080/commandes/10             # réponse normale
docker compose -p tp stop service-client                   # on simule une panne
curl localhost:8080/commandes/10             # quelques secondes puis réponse de secours
for i in 1 2 3 4 5 6; do curl -s localhost:8080/commandes/10; echo; done
curl localhost:8080/actuator/circuitbreakers # "state":"OPEN"
docker compose -p tp start service-client
make tp5-lent                                # le service répond en 10 secondes
make down
```

## Le problème
`service-commande` appelle `service-client` et attend sa réponse. Si celui-ci est en panne ou lent, la panne se propage. **Un service lent est souvent pire qu'un service arrêté.**

## Les protections
| Protection | Ce qu'elle fait | Réglage |
|---|---|---|
| Fallback | donne une réponse de secours au lieu d'une erreur | méthode de repli |
| Retry | réessaie | 3 essais, 1 s d'écart |
| Timeout | arrête d'attendre | 2 s |
| Disjoncteur (circuit breaker) | cesse d'appeler un service qui échoue trop | seuil 50 % sur 5 appels, 10 s de pause |

Le disjoncteur a trois états : **fermé** (tout va bien), **ouvert** (on n'appelle plus, la réponse de secours est immédiate), **semi-ouvert** (quelques essais pour voir si le service est revenu).

## Réponses aux questions

### Section 1 : impact de l'arrêt du service Client
Sans protection, Commande ne peut plus répondre correctement : la panne de Client devient la sienne.

### Section 4 : la panne
1. **Que se passe-t-il ?** L'appel échoue et Commande renvoie une erreur 500.
2. **Exception :** `ResourceAccessException`, causée par « Connection refused ».
3. **Peut-il répondre correctement ?** Non, bien qu'il soit toujours démarré.
4. **Est-ce souhaitable ?** Non : la panne d'un service ne devrait pas faire tomber ceux qui l'appellent.

### Section 5 : le fallback
1. **Encore en erreur ?** Non.
2. **Réponse :** « Service Client indisponible. Commande 10 traitée en mode dégradé. »
3. **Intérêt :** la panne est contenue ; l'utilisateur reçoit une réponse.

### Section 6 : Retry
1. **Combien de tentatives ?** 3, la première comprise.
2. **Combien de temps ?** Environ 2 secondes d'attente entre les essais ; environ 8 secondes mesurées avec Docker, car trouver un conteneur arrêté est lent.
3. **Utilité :** une panne très courte passe inaperçue. Mais face à un service totalement arrêté, cela triple les appels.

### Section 7 : le disjoncteur
1. **États :** fermé (CLOSED), ouvert (OPEN), semi-ouvert (HALF_OPEN).
2. **Pourquoi OPEN ?** Parce qu'au moins 50 % des 5 derniers appels ont échoué.
3. **En OPEN :** le service distant n'est plus appelé ; la réponse de secours est immédiate.
4. **Pourquoi HALF_OPEN ?** Pour vérifier avec quelques appels que le service est revenu, sans l'inonder.
5. **`wait-duration-in-open-state` :** la durée passée en OPEN avant de tester à nouveau (10 s).

### Section 8 : service lent
1. **Constat :** la réponse met 10 secondes.
2. et 3. **Avec plusieurs appels simultanés :** tous attendent ; les ressources de Commande restent occupées et il finit par ne plus pouvoir servir personne.

### Section 9 : timeout
L'appel est abandonné au bout de 2 secondes et compte comme un échec. Sans timeout on attendait 10 secondes à chaque appel ; avec, l'attente est bornée.

### Section 10 : tout combiné
| Scénario | Observation |
|---|---|
| Client en marche | réponse normale |
| Client arrêté | 3 essais, puis réponse de secours |
| Beaucoup d'échecs | disjoncteur ouvert, réponse de secours immédiate |
| Client redémarré | après 10 s, essais, puis disjoncteur refermé |
| Client lent | chaque essai coupé à 2 s, puis réponse de secours |

**Explication :** le timeout borne chaque essai, le retry absorbe les pannes courtes, le disjoncteur évite d'insister quand la panne dure, le fallback garantit toujours une réponse.

### Application : un philosophe ou une fourchette indisponible ou très lent
- **Ne jamais attendre sans limite** : un délai maximal sur chaque demande.
- **Ne pas bloquer les autres** : si la seconde fourchette n'arrive pas, rendre la première et réessayer plus tard, avec une pause au hasard.
- **Réessayer intelligemment**, et cesser d'appeler un voisin qui ne répond plus (disjoncteur).
- **Récupérer la fourchette d'un philosophe disparu** : un droit d'usage qui expire tout seul, comme les tickets éphémères de ZooKeeper (section 3.4 du projet).
- **Prévoir une réponse de repli** : le philosophe retourne penser au lieu de rester bloqué.

## Notre choix
La réponse de secours est placée sur le `Retry`, la couche la plus extérieure. Placée sur le disjoncteur, elle transformerait l'échec en succès avant que le `Retry` ne le voie.
