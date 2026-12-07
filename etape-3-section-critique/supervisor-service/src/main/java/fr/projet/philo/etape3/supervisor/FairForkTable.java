package fr.projet.philo.etape3.supervisor;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * VARIANTE « avec-verrou-equitable » : verrou ÉQUITABLE ({@code new ReentrantLock(true)}, les threads obtiennent le
 * verrou dans l'ordre d'arrivée) ET file FIFO des philosophes en attente.
 * <p>
 * Règle : un philosophe n'est servi que si sa paire est libre ET qu'aucun philosophe arrivé AVANT lui dans la file ne
 * partage une de ses fourchettes. Un philosophe refusé est mémorisé dans la file : il ne peut plus être doublé
 * indéfiniment, ce qui supprime la famine (voir FailleFamineTest de l'étape 2).
 * <p>
 * Un philosophe en panne ne doit pas bloquer la file : une attente non rafraîchie depuis {@code waiterTtlMs} est oubliée.
 * (Un bail sur les fourchettes détenues reste à faire : étape 3.4.)
 */
@Component
@Profile("avec-verrou-equitable")
public class FairForkTable implements ForkTable {

    private final Map<Integer, String> owners = new HashMap<>();
    /**
     * Philosophe → dernière fois où il a redemandé. L'ordre d'insertion est l'ordre d'arrivée (FIFO) : un
     * {@code put} sur une clé existante met à jour la valeur SANS changer sa position.
     */
    private final LinkedHashMap<String, Long> waiting = new LinkedHashMap<>();
    private final ReentrantLock lock = new ReentrantLock(true);   // verrou équitable
    private final int n;
    private final Clock clock;
    private final long waiterTtlMs;

    @Autowired
    public FairForkTable(@Value("${supervisor.forks:5}") int n, @Value("${supervisor.waiter-ttl-ms:5000}") long waiterTtlMs) {
        this(n, waiterTtlMs, Clock.systemUTC());
    }

    public FairForkTable(int n, long waiterTtlMs, Clock clock) {
        this.n = n;
        this.waiterTtlMs = waiterTtlMs;
        this.clock = clock;
    }

    @Override
    public boolean acquirePair(String philosopherId) {
        int a = ForkTable.indexOf(philosopherId);
        int b = (a + 1) % n;
        lock.lock();
        try {
            long now = clock.millis();
            expireStaleWaiters(now);
            if (philosopherId.equals(owners.get(a)) && philosopherId.equals(owners.get(b))) {
                return true;
            }
            waiting.put(philosopherId, now);           // garde sa place d'arrivée, rafraîchit son « dernier passage »
            if (!owners.containsKey(a) && !owners.containsKey(b) && noEarlierWaiterConflicts(philosopherId, a, b)) {
                waiting.remove(philosopherId);
                owners.put(a, philosopherId);
                owners.put(b, philosopherId);
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    private boolean noEarlierWaiterConflicts(String me, int a, int b) {
        for (String other : waiting.keySet()) {
            if (other.equals(me)) {
                return true;                         // tous ceux d'avant moi ne gênent pas : je suis servi
            }
            int oa = ForkTable.indexOf(other);
            int ob = (oa + 1) % n;
            if (oa == a || oa == b || ob == a || ob == b) {
                return false;                        // un plus ancien veut une de mes fourchettes : il passe d'abord
            }
        }
        return true;
    }

    private void expireStaleWaiters(long now) {
        Iterator<Map.Entry<String, Long>> it = waiting.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue() > waiterTtlMs) {
                it.remove();                         // attendant disparu (panne) : il ne doit pas bloquer les autres
            }
        }
    }

    @Override
    public void releasePair(String philosopherId) {
        lock.lock();
        try {
            int a = ForkTable.indexOf(philosopherId);
            owners.remove(a, philosopherId);
            owners.remove((a + 1) % n, philosopherId);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Map<Integer, String> snapshot() {
        lock.lock();
        try {
            return new TreeMap<>(owners);
        } finally {
            lock.unlock();
        }
    }

    /** File d'attente actuelle, dans l'ordre d'arrivée (pour les tests et le diagnostic). */
    public List<String> waitingQueue() {
        lock.lock();
        try {
            return new ArrayList<>(waiting.keySet());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public int size() {
        return n;
    }
}
