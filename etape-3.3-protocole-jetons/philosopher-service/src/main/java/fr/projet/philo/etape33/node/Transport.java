package fr.projet.philo.etape33.node;

import fr.projet.philo.etape33.protocol.Message;

/**
 * Envoi de messages aux autres philosophes. CONTRAT : les méthodes ne bloquent jamais l'appelant (le moteur de protocole
 * ne doit jamais attendre le réseau) ; un échec n'est jamais fatal, la retransmission périodique du nœud réessaiera.
 */
public interface Transport {

    /** Envoie à tous les autres philosophes (diffusion). */
    void broadcast(Message message);

    /** Envoie à un philosophe ; {@code onAck} est appelé si le receveur répond 2xx (accusé de réception). */
    void send(int to, Message message, Runnable onAck);
}
