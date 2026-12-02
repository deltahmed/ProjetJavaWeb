# Étape 5 — Verrouillage distribué avec ZooKeeper (§3.4)

## Fait
- Ensemble ZooKeeper de **3 nœuds** (quorum 2f+1 = 2, tolère 1 panne), philosophes avec **Apache Curator**.
- Fourchette k = `InterProcessMutex` sur `/diner/forks/k`. Même `AttributionStrategy` qu'à l'étape 4 (comparaison honnête). Acquisition en **ordre croissant**, timeout + backoff exponentiel avec gigue. Mode `LOCK_MODE=multi` : `InterProcessMultiLock` (tout ou rien).
- `ConnectionStateListener` : SUSPENDED/LOST ⇒ événement ERROR. **Jeton de clôture** = numéro séquentiel du znode détenteur, exposé dans `GET /api/state`.

## Mécanismes internes
- **Znodes éphémères séquentiels** : chaque tentative crée `/diner/forks/k/_c_<uuid>-lock-000000N`, supprimé si la session meurt.
- **Plus petit numéro = détenteur** ; chacun ne surveille que son **prédécesseur** (pas d'effet de troupeau) ⇒ file FIFO, équité.
- **Expiration de session** : panne d'un philosophe ⇒ znodes supprimés ⇒ fourchettes libérées (étapes 2 et 4 : perdues).
- **ZAB** : un leader ordonne toutes les écritures, validées à la majorité (quorum) ; élection si le leader tombe.
- Kafka récent : mode **KRaft** (Raft intégré), plus de ZooKeeper : un système de moins à exploiter, métadonnées dans un topic interne, démarrage et passage à l'échelle plus rapides.

## Piège : session expirée pendant le repas
Le philosophe croit détenir un verrou déjà perdu : un autre peut le prendre. Détection : `ConnectionStateListener`. Protection complète : le **fencing token** accompagne chaque écriture sur la ressource protégée, qui refuse un jeton plus petit que le dernier vu. Ici la ressource (manger) n'est pas écrite : nous détectons et signalons, sans fencing côté ressource (limite assumée).

## Choix
| Choix | Pourquoi | Écarté |
|---|---|---|
| Un mutex par fourchette, ordre croissant | anti-interblocage | verrou global (aucun parallélisme) |
| `multi` en option | comparer | seul `multi` (ordre non maîtrisé) |
| curator-test pour les tests | serveur ZK réel en mémoire, rapide | Testcontainers (utilisé ailleurs) |

## Mesures (Docker, 5 philosophes, mêmes durées 100–500 ms pense / 100–400 ms mange, ~60 s)
Voir `docs/comparaison-zookeeper.md`. ZooKeeper : 298 repas, Jain 0,9995. Arrêt du **leader ZK** : service continu (329 → 429 repas en 25 s), nouveau leader élu. Arrêt de **P3** : les autres continuent (459 → 587), fourchettes libérées automatiquement.

## Tests
`ZkForkAccessIT` : 5 philosophes (ordered et multi) sans violation, jamais 2 détenteurs (8 clients concurrents), expiration de session ⇒ libération, perte de session détectée, fencing token croissant.
