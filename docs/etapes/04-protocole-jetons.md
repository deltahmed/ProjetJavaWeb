# Étape 4 — Protocole distribué par jetons (§3.3)

## Ce qui a été fait
Voir [protocole.md](../protocole.md) (conception, preuves, séquences). Code : moteur pur `ProtocolEngine`, messages scellés, `AttributionStrategy` (ring/random/least-contended), acteur `ProtocolNode`, `HttpTransport` (Resilience4j), `FaultInjector` (`/admin/latency`, `/admin/drop-rate`, `/admin/pause`).

## Choix et alternatives
| Choix | Pourquoi | Écarté |
|---|---|---|
| Fonction pure + réseau simulé | tests exhaustifs et déterministes | logique dans des contrôleurs |
| Acteur mono-thread | pas d'état partagé | verrous partout |
| Acquisition ordonnée + verrou de jeton | anti-interblocage simple à prouver | wound-wait |
| Diffusion des demandes | personne ne sait où sont les jetons | annuaire (point central) |
| msgId déterministe | retransmission reconnaissable | UUID (doublons indétectables) |

## Concepts
Exclusion mutuelle distribuée, horloges de Lamport (priorité) et vectorielles (jointes aux messages), hiérarchie des ressources, livraison « au moins une fois » + déduplication = traitement effectivement unique, perte de vivacité d'un jeton et besoin de consensus.

## Pièges rencontrés
1. `ts = 0` (aucun événement HUNGRY avant) était pris pour « déjà servi » : le moteur impose désormais `ts = max(local, externe) + 1`.
2. Un test d'état partagé entre méthodes (`@SpringBootTest`) : `@DirtiesContext`.
3. Le jeton en transit vers un nœud tué reste en transit : voir limites.

## Résultats mesurés
Docker, 5 nœuds, `least-contended` : 440 repas en ~80 s, Jain 0,9986, **14,3 messages/repas**, aucune alerte. Avec latence de 300 ms sur P1 : correct, seulement plus lent. Après `docker stop` de P3 (détenteur de jetons) : les repas continuent tant que les paires évitent ses jetons, puis le système se dégrade (limite assumée).

## Tests
`ProtocolEngineTest` (16 règles), `SimulatedNetworkTest` (21 exécutions avec pertes 20 %, doublons, désordre ; invariants après chaque pas), `AttributionStrategyTest`, `ProtocolNodeUnitTest` (Mockito), `ProtocolNodeClusterTest` (concurrence, pertes, pause, limite), `FiveNodesIT` (5 services HTTP), `NodeControllerTest`.
