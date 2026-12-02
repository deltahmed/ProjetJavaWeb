# Loi d'Amdahl et performances

## Définition
Accélération maximale d'un programme dont une fraction est séquentielle.

## Intuition
S(p) = 1/((1−f)+f/p) : la partie séquentielle domine à grand p.

## Dans notre projet
`Benchmark`, `bench/plot.py`, `docs/performances.md` : accélération, efficacité, seuil de rentabilité.

## Fonctionnement interne (grandes lignes)
Efficacité = S(p)/p ; surcoût de coordination et de sérialisation.

## Alternatives
Loi de Gustafson (taille du problème croissante).

## Limites
Mesures sur une seule machine : les workers se partagent les cœurs.

## Auto-évaluation
1. Que signifie une efficacité de 0,3 ?
2. Pourquoi 8 workers sont-ils plus lents que 4 ?
3. Quand la distribution devient-elle rentable ?
