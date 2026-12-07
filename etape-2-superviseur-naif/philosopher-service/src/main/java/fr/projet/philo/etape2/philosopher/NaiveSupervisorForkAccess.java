package fr.projet.philo.etape2.philosopher;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.ForkAccess;
import fr.projet.philo.commun.Sleeper;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;

/**
 * Philosophe NAÏF face au superviseur : pour chaque fourchette, il demande « disponible ? », puis la réclame ;
 * il fait la gauche, attend {@code delayBetweenForksMs}, puis la droite. Il TIENT sa gauche pendant qu'il attend la
 * droite : c'est la condition « détention et attente » de Coffman, et avec la symétrie, l'interblocage devient possible.
 * <p>
 * Si le superviseur est injoignable, {@link #acquire()} réessaie sans fin : le superviseur est un point unique de
 * défaillance (le philosophe ne mange plus, mais ne plante pas).
 */
public class NaiveSupervisorForkAccess implements ForkAccess {

    private final RestClient supervisor;
    private final EventEmitter emitter;
    private final String philosopherId;
    private final int left;
    private final int right;
    private final long delayBetweenForksMs;
    private final long pollMs;
    private final Sleeper sleeper;

    public NaiveSupervisorForkAccess(RestClient supervisor, EventEmitter emitter, String philosopherId, int left, int right,
                                     long delayBetweenForksMs, long pollMs, Sleeper sleeper) {
        this.supervisor = supervisor;
        this.emitter = emitter;
        this.philosopherId = philosopherId;
        this.left = left;
        this.right = right;
        this.delayBetweenForksMs = delayBetweenForksMs;
        this.pollMs = pollMs;
        this.sleeper = sleeper;
    }

    @Override
    public void acquire() throws InterruptedException {
        take(left);
        if (delayBetweenForksMs > 0) {
            sleeper.sleep(delayBetweenForksMs);   // fenêtre où tous les voisins prennent leur gauche
        }
        take(right);
    }

    /** Boucle « demander jusqu'à obtenir ». FORK_REQUESTED alimente le graphe d'attente du moniteur. */
    private void take(int fork) throws InterruptedException {
        emitter.emit(EventType.FORK_REQUESTED, List.of(fork), Map.of());
        while (!tryAcquire(fork)) {
            sleeper.sleep(pollMs);
        }
        emitter.emit(EventType.FORK_ACQUIRED, List.of(fork), Map.of());
    }

    private boolean tryAcquire(int fork) {
        try {
            Map<?, ?> available = supervisor.get().uri("/api/forks/{id}", fork).retrieve().body(Map.class);
            if (available == null || !Boolean.TRUE.equals(available.get("available"))) {
                return false;                       // « disponible ? » → non : on n'insiste pas
            }
            return supervisor.post().uri("/api/forks/{id}/acquire", fork).body(Map.of("philosopherId", philosopherId))
                    .exchange((req, res) -> res.getStatusCode().value() == 200);  // 409 = prise entre-temps
        } catch (RuntimeException e) {
            emitter.emit(EventType.ERROR, List.of(fork), Map.of("cause", String.valueOf(e.getMessage())));
            return false;                           // superviseur injoignable : réessayer
        }
    }

    @Override
    public List<Integer> forks() {
        return List.of(left, right);
    }

    @Override
    public void release() {
        for (int fork : List.of(left, right)) {
            try {
                supervisor.post().uri("/api/forks/{id}/release", fork).body(Map.of("philosopherId", philosopherId))
                        .retrieve().toBodilessEntity();
                emitter.emit(EventType.FORK_RELEASED, List.of(fork), Map.of());
            } catch (RuntimeException e) {
                emitter.emit(EventType.ERROR, List.of(fork), Map.of("cause", "release: " + e.getMessage()));
            }
        }
    }
}
