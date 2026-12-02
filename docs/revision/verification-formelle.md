# Vérification formelle (TLA+)

## Définition
Prouver ou explorer exhaustivement un modèle d'algorithme.

## Intuition
Les tests ne couvrent pas tous les entrelacements ; le model checking le fait sur un petit modèle.

## Dans notre projet
`docs/formel/Jetons.tla` (esquisse non exécutée ici).

## Fonctionnement interne (grandes lignes)
États, actions, invariants (sûreté), propriétés temporelles (vivacité) sous équité.

## Alternatives
Alloy, SPIN, Ivy, preuves Coq/Isabelle.

## Limites
Modèle réduit (3 philosophes) ; écart modèle/code.

## Auto-évaluation
1. Que vérifie TLC ?
2. Différence invariant/propriété de vivacité ?
3. Pourquoi 3 philosophes ?
