package fr.projet.philo.philosopher.token;

/**
 * Envoi de messages vers un autre philosophe.
 * <b>Contrat</b> : ne bloque jamais l'appelant et ne rappelle jamais le nœud de façon synchrone
 * (le nœud appelle le transport en tenant son verrou ; un appel synchrone pourrait créer un interblocage entre nœuds).
 * La livraison n'est PAS garantie : le protocole retransmet.
 */
public interface Transport {

    void sendRequest(int to, RequestMsg message);

    /** @param onAck appelé quand le destinataire a accusé réception (HTTP 2xx). */
    void sendToken(int to, TokenMsg message, Runnable onAck);
}
