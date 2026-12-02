# Plan minuté (≈ 18 min)

| # | Diapo | Durée | Message clé | Ce que je dis |
|---|---|---|---|---|
| 1 | Titre | 0:20 | On part du naïf pour arriver au distribué | « Je vais vous montrer comment un problème de cours devient un système distribué observable, en cherchant à toujours expliquer pourquoi chaque mécanisme est là. » |
| 2 | Plan | 0:20 | 8 étapes | « Chaque étape a sa commande et son tag git. » |
| 3 | Étape 1 | 1:00 | Lamport sans communication n'a pas de valeur causale | « Ici les philosophes ne se parlent pas : l'ordre (lamport, id) du moniteur est déterministe mais pas causal. » |
| 4 | Étape 2 | 1:30 | Le naïf échoue de 7 façons | « Une HashMap non synchronisée et un vérifier-puis-écrire : on constate l'interblocage, la course, le vol, la famine, la panne, le point unique de défaillance et le modèle mémoire — chacun par un test. » |
| 5 | Coffman | 1:00 | Casser une condition suffit | « La paire atomique casse la détention et l'attente. » |
| 6 | Étape 3 | 1:30 | Le verrou corrige la course, mais dans une JVM | « Sans verrou le moniteur alerte ; avec verrou zéro violation sur 200 répétitions de 200 threads ; mais deux répliques ont deux verrous. » |
| 7 | Étape 4 | 2:00 | Jetons versionnés, pas de superviseur | « Chaque fourchette a un jeton unique ; on diffuse les demandes ; le détenteur cède au plus ancien (ts, id). » |
| 8 | Preuves | 2:00 | Trois arguments, trois invariants | « Sûreté : on retire le jeton avant l'envoi et on n'accepte qu'une version plus grande. Pas d'interblocage : ordre croissant. Équité : ordre total. » |
| 9 | Transfert fiable | 1:30 | Au moins une fois + dédoublonnage | « Si l'ACK est perdu, on renvoie le même message ; le récepteur l'ignore. Si le récepteur meurt avec le jeton, on perd la vivacité, pas la sûreté. » |
| 10 | Démo étape 4 | 2:00 | Voir les jetons tourner | (voir demo.md) |
| 11 | Étape 5 | 1:30 | ZooKeeper résout la panne | « Les znodes éphémères sont liés à la session : un philosophe mort libère ses fourchettes. » |
| 12 | Comparaison | 1:00 | Chiffres honnêtes | « 336 contre 298 repas, indicatif ; la vraie différence est la tolérance aux pannes. » |
| 13 | Tests | 1:30 | Limites des tests | « Les tests montrent la présence de bogues, pas leur absence ; d'où l'esquisse TLA+. » |
| 14 | Master-Worker | 1:30 | Distribution non rentable ici | « Relance, spéculation, idempotence ; mais mes mesures montrent que pour des degrés le coût JSON domine, c'est Amdahl. » |
| 15 | DevOps | 1:00 | Reproductible et observable | « Kafka KRaft, Prometheus, Grafana provisionné, logs JSON, Kubernetes StatefulSet. » |
| 16 | Limites | 1:00 | Je connais mes faiblesses | « Jeton perdu, état volatil, K8s/CI non exécutés ici. » |
