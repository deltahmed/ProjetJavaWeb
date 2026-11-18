package fr.projet.philo.philosopher.token;

import java.util.Map;

/**
 * Transfert du jeton d'une fourchette.
 *
 * @param fork       fourchette dont on transfère le jeton
 * @param version    numéro de transfert, strictement croissant : un doublon porte la même version
 * @param lastServed pour chaque demandeur, dernier horodatage servi pour cette fourchette (voyage avec le jeton)
 * @param from       émetteur
 * @param lamport    horloge de l'émetteur (règle de réception de Lamport)
 */
public record TokenMsg(int fork, long version, Map<Integer, Long> lastServed, int from, long lamport) {
}
