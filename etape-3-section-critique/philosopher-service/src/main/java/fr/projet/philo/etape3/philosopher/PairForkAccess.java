package fr.projet.philo.etape3.philosopher;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.ForkAccess;
import fr.projet.philo.commun.Sleeper;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;

/**
 * Le philosophe demande SES DEUX fourchettes en une seule requête ({@code acquire-pair}) : le superviseur répond
 * « les deux » (200) ou « aucune » (409). Il ne tient donc jamais une fourchette en attendant l'autre : la condition
 * de Coffman « détention et attente » est cassée, l'interblocage de l'étape 2 est impossible.
 */
public class PairForkAccess implements ForkAccess {

    private final RestClient supervisor;
    private final EventEmitter emitter;
    private final String philosopherId;
    private final int left;
    private final int right;
    private final long pollMs;
    private final Sleeper sleeper;

    public PairForkAccess(RestClient supervisor, EventEmitter emitter, String philosopherId, int left, int right,
                          long pollMs, Sleeper sleeper) {
        this.supervisor = supervisor;
        this.emitter = emitter;
        this.philosopherId = philosopherId;
        this.left = left;
        this.right = right;
        this.pollMs = pollMs;
        this.sleeper = sleeper;
    }

    @Override
    public void acquire() throws InterruptedException {
        emitter.emit(EventType.FORK_REQUESTED, forks(), Map.of());
        while (!tryAcquirePair()) {
            sleeper.sleep(pollMs);                   // 409 : réessayer (le superviseur équitable garde notre place)
        }
        emitter.emit(EventType.FORK_ACQUIRED, forks(), Map.of());
    }

    private boolean tryAcquirePair() {
        try {
            return supervisor.post().uri("/api/forks/acquire-pair").body(Map.of("philosopherId", philosopherId))
                    .exchange((req, res) -> res.getStatusCode().value() == 200);
        } catch (RuntimeException e) {
            emitter.emit(EventType.ERROR, forks(), Map.of("cause", String.valueOf(e.getMessage())));
            return false;                            // superviseur injoignable : réessayer
        }
    }

    @Override
    public List<Integer> forks() {
        return List.of(left, right);
    }

    @Override
    public void release() {
        try {
            supervisor.post().uri("/api/forks/release-pair").body(Map.of("philosopherId", philosopherId))
                    .retrieve().toBodilessEntity();
            emitter.emit(EventType.FORK_RELEASED, forks(), Map.of());
        } catch (RuntimeException e) {
            emitter.emit(EventType.ERROR, forks(), Map.of("cause", "release: " + e.getMessage()));
        }
    }
}
