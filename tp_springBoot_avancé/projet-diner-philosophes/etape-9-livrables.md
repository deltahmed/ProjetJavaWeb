# Étape 9 — Livrables et préparation de l'oral

## 1. Objectif
Pouvoir **présenter et défendre** chaque ligne importante sans aide : rapport, diapositives, démonstrations, banque de questions, fiches de révision.

## 2. Ce qui existe
| Livrable | Fichier |
|---|---|
| Présentation du projet, commandes, ports | `README.md` |
| Rapport technique (intro, architecture, étapes, protocole, comparaison, tests, perfs, DevOps, difficultés, limites, références) | `docs/rapport.md` |
| Résultats chiffrés des tests | `docs/resultats-tests.md` |
| Diapositives Marp, plan minuté avec texte, démos pas à pas avec plan B | `docs/oral/` |
| 145 questions de jury avec réponses, par thème | `docs/questions.md` |
| Faiblesses réelles et comment y répondre | `docs/questions-pieges.md` |
| 19 fiches de révision (concept ou outil) | `docs/revision/` |
| Carte du code et parcours de lecture | `docs/carte-du-code.md` |
| Glossaire, couverture du sujet | `docs/glossaire.md`, `docs/couverture-sujet.md` |

## 3. Comment préparer l'oral
1. Lire ces fichiers `docs/cours/etape-N-*.md` dans l'ordre : chaque étape répond à la limite de la précédente (interblocage → paire atomique → verrou local → jetons → ZooKeeper).
2. Parcourir le code dans l'ordre de `docs/carte-du-code.md`.
3. Répéter les démos de `docs/oral/demo.md`.
4. Travailler `docs/questions.md` et surtout `docs/questions-pieges.md` : savoir dire **honnêtement** ce qui n'est pas prouvé.

## 4. Fil rouge à retenir
- **Étape 1** : pas de temps global ⇒ Lamport (causalité sans réciproque).
- **Étape 2** : sans coordination, les 4 conditions de Coffman + TOCTOU + modèle mémoire.
- **Étape 3** : atomicité de la paire supprime l'interblocage ; un verrou ne vaut que dans une JVM.
- **Étape 4** : exclusion mutuelle distribuée par jetons versionnés ; sûreté (retrait avant envoi), pas d'interblocage (ordre), équité ((ts,id)) ; limite : jeton perdu ⇒ consensus.
- **Étape 5** : ZooKeeper (znodes éphémères séquentiels, quorum, sessions) résout la panne ; piège : session expirée ⇒ fencing.
- **Étape 6** : les tests montrent des bogues, pas leur absence ⇒ TLA+.
- **Étape 7** : Master-Worker ; idempotence, spéculation, Amdahl ; la distribution n'est pas toujours rentable.
- **Étape 8** : reproductibilité et observabilité.

## 5. Ce qu'il ne faut pas prétendre
Pas de preuve formelle (esquisse TLA+ non exécutée) ; compose, Kubernetes, CI non exécutés dans l'environnement de génération ; comparaison jetons/ZooKeeper sur une seule exécution de 60 s ; mesures sur une machine.
