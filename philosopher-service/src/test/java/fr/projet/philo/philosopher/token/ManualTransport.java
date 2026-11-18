package fr.projet.philo.philosopher.token;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Transport de test : mémorise les messages au lieu de les envoyer ; le test décide quoi livrer, et dans quel ordre. */
class ManualTransport implements Transport {

    record SentRequest(int to, RequestMsg msg) {
    }

    record SentToken(int to, TokenMsg msg, Runnable onAck) {
    }

    final List<SentRequest> requests = new CopyOnWriteArrayList<>();
    final List<SentToken> tokens = new CopyOnWriteArrayList<>();

    @Override
    public void sendRequest(int to, RequestMsg message) {
        requests.add(new SentRequest(to, message));
    }

    @Override
    public void sendToken(int to, TokenMsg message, Runnable onAck) {
        tokens.add(new SentToken(to, message, onAck));
    }

    void clear() {
        requests.clear();
        tokens.clear();
    }
}
