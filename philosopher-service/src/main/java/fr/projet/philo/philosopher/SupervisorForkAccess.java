package fr.projet.philo.philosopher;

import java.util.Map;
import java.util.Random;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * ÉTAPES 2 et 3 : accès aux fourchettes via le superviseur central.
 * <ul>
 *   <li>mode {@code supervisor-naive} : demande la 1re fourchette, PUIS la 2e (§2) -> interblocage possible ;</li>
 *   <li>mode {@code supervisor-pair} : demande les deux ensemble, tout ou rien (§3) -> pas d'interblocage ici.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "philosopher.mode", havingValue = "supervisor-naive")
public class SupervisorForkAccess implements ForkAccess {

    private final RestClient client;
    private final PhilosopherProperties props;
    private final boolean pair;
    private final Random random = new Random();

    @Autowired
    public SupervisorForkAccess(RestClient.Builder builder, PhilosopherProperties props) {
        this.client = builder.baseUrl(props.supervisorUrl()).build();
        this.props = props;
        this.pair = false;
    }

    /** Variante §3 : voir {@link SupervisorPairForkAccess}. */
    SupervisorForkAccess(RestClient client, PhilosopherProperties props, boolean pair) {
        this.client = client;
        this.props = props;
        this.pair = pair;
    }

    @Override
    public void acquire() throws InterruptedException {
        if (pair) {
            while (!tryAcquirePair()) {
                Thread.sleep(20 + random.nextInt(30)); // attente active avec aléa pour désynchroniser les clients
            }
            return;
        }
        acquireOne(props.firstFork());
        Thread.sleep(props.betweenForksMs());          // fenêtre pendant laquelle les voisins peuvent s'imbriquer
        acquireOne(props.secondFork());
    }

    private void acquireOne(int fork) throws InterruptedException {
        while (true) {
            Map<?, ?> state = client.get().uri("/forks/{f}", fork).retrieve().body(Map.class);
            if (Boolean.TRUE.equals(state.get("available")) && tryAcquire(fork)) {
                return;
            }
            Thread.sleep(20 + random.nextInt(30));
        }
    }

    private boolean tryAcquire(int fork) {
        return client.post().uri("/forks/{f}/acquire?philosopher={p}", fork, props.id())
                .exchange((req, res) -> res.getStatusCode().is2xxSuccessful());
    }

    private boolean tryAcquirePair() {
        return client.post().uri("/forks/acquire-pair?philosopher={p}&first={a}&second={b}",
                props.id(), props.firstFork(), props.secondFork())
                .exchange((req, res) -> res.getStatusCode().is2xxSuccessful());
    }

    @Override
    public void release() {
        if (pair) {
            client.post().uri("/forks/release-pair?philosopher={p}&first={a}&second={b}",
                    props.id(), props.firstFork(), props.secondFork()).retrieve().toBodilessEntity();
        } else {
            client.post().uri("/forks/{f}/release?philosopher={p}", props.firstFork(), props.id())
                    .retrieve().toBodilessEntity();
            client.post().uri("/forks/{f}/release?philosopher={p}", props.secondFork(), props.id())
                    .retrieve().toBodilessEntity();
        }
    }
}
