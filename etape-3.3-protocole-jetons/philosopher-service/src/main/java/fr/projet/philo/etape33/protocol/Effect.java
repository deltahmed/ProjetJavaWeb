package fr.projet.philo.etape33.protocol;

/**
 * Ce que le moteur DEMANDE à son environnement de faire. Le moteur ne fait jamais d'entrée-sortie lui-même :
 * c'est ce qui le rend pur et testable. Les horloges vectorielles des messages sont remplies par l'environnement à l'envoi.
 */
public sealed interface Effect {

    /** Diffuser une demande à tous les autres philosophes. */
    record BroadcastRequest(Message.Request message) implements Effect {
    }

    /** Diffuser la fin de repas à tous les autres philosophes. */
    record BroadcastRelease(Message.Release message) implements Effect {
    }

    /** Envoyer le jeton à {@code to} (et le renvoyer tant que non acquitté). */
    record SendToken(int to, Message.Token message) implements Effect {
    }

    /** Le philosophe attend désormais cette fourchette (alimente le graphe d'attente du moniteur). */
    record Requested(int fork) implements Effect {
    }

    /** Le philosophe a verrouillé le jeton de cette fourchette pour son repas. */
    record Locked(int fork) implements Effect {
    }

    /** Il détient les deux jetons : il peut manger. */
    record StartEating() implements Effect {
    }

    /** Jeton accepté (nouvelle version) : pour les événements et métriques. */
    record TokenAccepted(int fork, long version, int from) implements Effect {
    }

    /** Message ignoré (doublon, version périmée, demande déjà servie) : pour les métriques. */
    record Ignored(String reason, String msgId) implements Effect {
    }
}
