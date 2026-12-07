package fr.projet.philo.etape33.protocol;

/** Tout ce qui peut arriver à un nœud : une entrée du moteur de protocole. */
public sealed interface Input {

    /** Le philosophe a faim et veut la paire {x, y}. {@code ts} = horodatage de Lamport de sa faim (sa priorité). */
    record Hunger(long ts, int x, int y) implements Input {
    }

    /** Le philosophe a fini de manger. */
    record Finished() implements Input {
    }

    record RequestReceived(Message.Request message) implements Input {
    }

    record TokenReceived(Message.Token message) implements Input {
    }

    record ReleaseReceived(Message.Release message) implements Input {
    }

    /** Le receveur a répondu 2xx au jeton {@code (fork, version)} : le transfert est acquitté. */
    record TokenAcked(int fork, long version) implements Input {
    }

    /** Le délai de retransmission est écoulé : rediffuser la demande et renvoyer les jetons non acquittés. */
    record Timeout() implements Input {
    }
}
