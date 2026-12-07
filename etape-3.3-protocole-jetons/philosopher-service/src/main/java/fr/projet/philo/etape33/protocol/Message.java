package fr.projet.philo.etape33.protocol;

import java.util.List;
import java.util.Map;

/**
 * Messages échangés entre philosophes (format JSON sur HTTP). Interface SCELLÉE : le compilateur vérifie que tout
 * {@code switch} traite tous les types.
 * <p>
 * Chaque message porte un {@code msgId} DÉTERMINISTE (dérivé de son contenu) : une retransmission a exactement le même
 * identifiant, ce qui permet au receveur de la reconnaître (traitement effectivement unique sur livraison « au moins une fois »).
 * {@code lamport} et {@code vector} sont les horloges de l'émetteur au moment de l'envoi.
 * <p>
 * L'accusé de réception (ACK) d'un jeton est la réponse HTTP 2xx : il n'a pas de corps propre (voir {@link Input.TokenAcked}).
 */
public sealed interface Message {

    String msgId();

    int from();

    long lamport();

    /** REQUEST : « je veux la paire {@code forks} ; j'attends maintenant la fourchette {@code needed} ». Diffusé à tous. */
    record Request(String msgId, int from, long ts, int seq, List<Integer> forks, int needed, long lamport,
                   Map<String, Long> vector) implements Message {
    }

    /** TOKEN : le jeton unique de la fourchette {@code fork}, version {@code version}, avec les dernières demandes servies. */
    record Token(String msgId, int from, int fork, long version, Map<Integer, Long> lastServed, long lamport,
                 Map<String, Long> vector) implements Message {
    }

    /** RELEASE : « j'ai fini de manger » ; chacun peut oublier mes demandes d'horodatage ≤ {@code ts}. Diffusé à tous. */
    record Release(String msgId, int from, long ts, long lamport, Map<String, Long> vector) implements Message {
    }

    static String requestId(int from, int seq, int needed) {
        return "R" + from + "-" + seq + "-" + needed;
    }

    static String tokenId(int fork, long version) {
        return "T" + fork + "-v" + version;
    }

    static String releaseId(int from, int seq) {
        return "L" + from + "-" + seq;
    }
}
