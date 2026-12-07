package fr.projet.philo.etape34;

import fr.projet.philo.commun.EventEmitter;
import fr.projet.philo.commun.EventType;
import fr.projet.philo.commun.ForkAccess;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.random.RandomGenerator;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.recipes.locks.InterProcessLock;
import org.apache.curator.framework.recipes.locks.InterProcessMultiLock;
import org.apache.curator.framework.recipes.locks.InterProcessMutex;
import org.apache.curator.framework.state.ConnectionState;
import org.apache.curator.framework.state.ConnectionStateListener;

/**
 * Fourchette = {@link InterProcessMutex} sur {@code /diner/forks/{k}}.
 * <ul>
 *   <li>mécanisme : chaque tentative crée un znode ÉPHÉMÈRE SÉQUENTIEL sous le chemin ; le plus petit numéro détient le
 *       verrou, les autres surveillent UNIQUEMENT leur prédécesseur (pas d'effet de troupeau) ⇒ file FIFO, équité ;</li>
 *   <li>panne : znode éphémère lié à la SESSION ; si le philosophe tombe, la session expire et ZooKeeper supprime son znode :
 *       les fourchettes sont libérées automatiquement (contrairement aux étapes 2 et 3.3) ;</li>
 *   <li>anti-interblocage : acquisition dans l'ORDRE CROISSANT des indices (hiérarchie des ressources) ;</li>
 *   <li>piège : session expirée pendant le repas ⇒ on croit détenir un verrou perdu. {@link ConnectionStateListener} détecte
 *       SUSPENDED/LOST ; le JETON DE CLÔTURE (numéro séquentiel du znode, croissant) permettrait à une ressource protégée
 *       de refuser un ancien détenteur.</li>
 * </ul>
 */
public class ZkForkAccess implements ForkAccess, ConnectionStateListener {

    public static final String ROOT = "/diner/forks/";

    private final CuratorFramework client;
    private final EventEmitter emitter;
    private final int n;
    private final int me;
    private final AttributionStrategy strategy;
    private final RandomGenerator random;
    private final boolean multi;
    private final long lockTimeoutMs;
    private final Map<Integer, InterProcessMutex> mutexes = new HashMap<>();
    private final AtomicBoolean sessionLost = new AtomicBoolean();
    private final AtomicLong timeouts = new AtomicLong();
    private final AtomicLong lastFencing = new AtomicLong(-1);
    private volatile List<Integer> held = List.of();
    private volatile InterProcessMultiLock multiLock;

    public ZkForkAccess(CuratorFramework client, EventEmitter emitter, int n, int me, AttributionStrategy strategy,
                        RandomGenerator random, String lockMode, long lockTimeoutMs) {
        this.client = client;
        this.emitter = emitter;
        this.n = n;
        this.me = me;
        this.strategy = strategy;
        this.random = random;
        this.multi = "multi".equals(lockMode);
        this.lockTimeoutMs = lockTimeoutMs;
        for (int k = 0; k < n; k++) {
            mutexes.put(k, new InterProcessMutex(client, ROOT + k));
        }
        client.getConnectionStateListenable().addListener(this);
    }

    @Override
    public void acquire() throws InterruptedException {
        int[] pair = strategy.choose(me, n, Map.of(), random);
        int a = Math.min(pair[0], pair[1]);          // ordre croissant : exclut l'attente circulaire
        int b = Math.max(pair[0], pair[1]);
        long backoff = 20;
        while (true) {
            emitter.emit(EventType.FORK_REQUESTED, List.of(a, b), Map.of());
            try {
                if (tryBoth(a, b)) {
                    held = List.of(a, b);
                    lastFencing.set(fencingToken(a));
                    emitter.emit(EventType.FORK_ACQUIRED, held, Map.of("fencing", String.valueOf(lastFencing.get())));
                    return;
                }
                timeouts.incrementAndGet();
                emitter.emit(EventType.TIMEOUT, List.of(a, b), Map.of("backoffMs", String.valueOf(backoff)));
            } catch (InterruptedException e) {
                throw e;
            } catch (Exception e) {
                emitter.emit(EventType.ERROR, List.of(a, b), Map.of("cause", String.valueOf(e.getMessage())));
            }
            Thread.sleep(backoff + random.nextLong(backoff));      // backoff exponentiel avec gigue
            backoff = Math.min(backoff * 2, 1000);
        }
    }

    private boolean tryBoth(int a, int b) throws Exception {
        if (multi) {
            // InterProcessMultiLock : tout ou rien, relâche ce qui est déjà pris si une acquisition échoue
            InterProcessMultiLock lock = new InterProcessMultiLock(List.<InterProcessLock>of(mutexes.get(a), mutexes.get(b)));
            if (lock.acquire(lockTimeoutMs, TimeUnit.MILLISECONDS)) {
                multiLock = lock;
                return true;
            }
            return false;
        }
        if (!mutexes.get(a).acquire(lockTimeoutMs, TimeUnit.MILLISECONDS)) {
            return false;
        }
        boolean second = false;
        try {
            second = mutexes.get(b).acquire(lockTimeoutMs, TimeUnit.MILLISECONDS);
        } finally {
            if (!second) {
                mutexes.get(a).release();                          // ne pas garder a en échouant sur b (évite tout blocage prolongé)
            }
        }
        return second;
    }

    /** Numéro séquentiel du znode détenteur : croissant à chaque attribution de la fourchette = jeton de clôture. */
    long fencingToken(int fork) {
        try {
            // Curator renvoie les participants déjà triés par numéro séquentiel : le premier détient le verrou.
            // Ne pas retrier par nom : les noms commencent par un identifiant aléatoire.
            String first = mutexes.get(fork).getParticipantNodes().iterator().next();
            return Long.parseLong(first.substring(first.length() - 10));
        } catch (Exception e) {
            return -1;
        }
    }

    @Override
    public List<Integer> forks() {
        return held;
    }

    @Override
    public void release() {
        List<Integer> toRelease = held;
        held = List.of();
        try {
            if (multi) {
                if (multiLock != null) {
                    multiLock.release();
                }
            } else {
                for (int i = toRelease.size() - 1; i >= 0; i--) {
                    mutexes.get(toRelease.get(i)).release();
                }
            }
        } catch (Exception e) {
            // session perdue : les znodes éphémères ont déjà disparu, rien à libérer
            emitter.emit(EventType.ERROR, toRelease, Map.of("cause", "release: " + e.getMessage()));
        }
        for (int fork : toRelease) {
            emitter.emit(EventType.FORK_RELEASED, List.of(fork), Map.of());
        }
    }

    @Override
    public void stateChanged(CuratorFramework c, ConnectionState state) {
        if (state == ConnectionState.LOST || state == ConnectionState.SUSPENDED) {
            sessionLost.set(state == ConnectionState.LOST);
            emitter.emit(EventType.ERROR, held, Map.of("cause", "connexion ZooKeeper " + state
                    + " : les verrous détenus ne sont plus garantis"));
        } else if (state == ConnectionState.RECONNECTED) {
            sessionLost.set(false);
            emitter.emit(EventType.RETRY, held, Map.of("cause", "connexion ZooKeeper rétablie"));
        }
    }

    public boolean sessionLost() {
        return sessionLost.get();
    }

    public long timeouts() {
        return timeouts.get();
    }

    public long lastFencingToken() {
        return lastFencing.get();
    }
}
