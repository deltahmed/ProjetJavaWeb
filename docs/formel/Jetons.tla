---- MODULE Jetons ----
\* Esquisse TLA+ du protocole de l'étape 4 (3 philosophes, jetons uniques). NON EXÉCUTÉE dans l'environnement de génération.
EXTENDS Naturals, FiniteSets
CONSTANTS Phil, Fork
VARIABLES holder,   \* holder[f] = philosophe détenteur du jeton f, ou "transit"
          eating    \* eating[p] = ensemble de fourchettes utilisées par p (vide si p ne mange pas)

TypeOK == /\ holder \in [Fork -> Phil \cup {"transit"}]
          /\ eating \in [Phil -> SUBSET Fork]

\* Sûreté : une fourchette n'est jamais utilisée par deux philosophes
MutualExclusion == \A f \in Fork : \A p, q \in Phil : (p # q) => ~(f \in eating[p] /\ f \in eating[q])

\* Manger exige de détenir les jetons
Holds == \A p \in Phil : \A f \in eating[p] : holder[f] = p

Init == /\ holder \in [Fork -> Phil]
        /\ eating = [p \in Phil |-> {}]

StartEating(p, S) == /\ S \subseteq Fork /\ Cardinality(S) = 2 /\ \A f \in S : holder[f] = p
                     /\ eating[p] = {} /\ eating' = [eating EXCEPT ![p] = S] /\ UNCHANGED holder
StopEating(p)     == /\ eating[p] # {} /\ eating' = [eating EXCEPT ![p] = {}] /\ UNCHANGED holder
Give(f, p, q)     == /\ holder[f] = p /\ \A r \in Phil : f \notin eating[r]
                     /\ holder' = [holder EXCEPT ![f] = q] /\ UNCHANGED eating

Next == \/ \E p \in Phil, S \in SUBSET Fork : StartEating(p, S)
        \/ \E p \in Phil : StopEating(p)
        \/ \E f \in Fork, p, q \in Phil : Give(f, p, q)

Spec == Init /\ [][Next]_<<holder, eating>>
\* Vivacité (à vérifier avec équité faible) : \A p : (demande(p)) ~> (eating[p] # {})
THEOREM Spec => [](TypeOK /\ MutualExclusion /\ Holds)
====
