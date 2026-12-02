# Protocole distribué par jetons (étape 4)

## Définition
Un jeton par fourchette ; détenir les deux jetons = manger.

## Intuition
Priorités (ts,id), diffusion des demandes, versions de jetons, retransmissions idempotentes, acquisition ordonnée.

## Dans notre projet
`protocol/ProtocolEngine` (pur), `NodeState`, `Message`, `ProtocolNode` (acteur), `HttpTransport`, `AttributionStrategy`.

## Fonctionnement interne (grandes lignes)
Hunger → REQUEST(a) → TOKEN(a) verrouillé → REQUEST(b) → TOKEN(b) → manger → RELEASE → céder aux demandeurs prioritaires.

## Alternatives
Ricart-Agrawala, Suzuki-Kasami, Chandy-Misra, wound-wait.

## Limites
Un nœud mort avec un jeton le fait perdre ; état en mémoire ; 3(N−1)+2 messages.

## Auto-évaluation
1. Que se passe-t-il si un ACK est perdu ?
2. Pourquoi retirer le jeton avant l'envoi ?
3. Pourquoi ne cède-t-on jamais Ta ?
