package fr.projet.philo.philosopher.token;

import java.util.List;

/**
 * Demande diffusée à tous les autres philosophes.
 *
 * @param requester identifiant du demandeur
 * @param ts        horodatage logique (Lamport) pris au moment où le demandeur a eu faim
 * @param forks     la paire {a, b} souhaitée, triée (a &lt; b)
 * @param needed    la fourchette attendue MAINTENANT (a puis b) : c'est elle que le destinataire mémorise
 */
public record RequestMsg(int requester, long ts, List<Integer> forks, int needed) {
}
