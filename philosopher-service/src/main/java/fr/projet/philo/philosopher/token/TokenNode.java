package fr.projet.philo.philosopher.token;

import fr.projet.philo.common.LamportClock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Logique complète d'un philosophe dans le protocole par jetons (voir docs/protocole.md).
 * Aucune dépendance à Spring ni à HTTP : seul {@link Transport} sort du nœud.
 * <p>
 * Concurrence : TOUT l'état est protégé par un seul verrou ; les envois réseau sont asynchrones (contrat de Transport).
 */
public class TokenNode {

    public enum State { IDLE, WAITING, EATING }

    private record InTransit(int to, long version, Map<Integer, Long> lastServed) {
    }

    private static final int TRACE_LIMIT = 500;

    private final int id;
    private final int n;
    private final Transport transport;
    private final LamportClock clock;

    private final ReentrantLock lock = new ReentrantLock();
    private final Condition changed = lock.newCondition();

    // --- état par fourchette (indices 0..n-1) ---
    private final boolean[] hasToken;
    private final long[] version;
    private final List<Map<Integer, Long>> lastServed = new ArrayList<>();
    private final List<Map<Integer, Long>> pending = new ArrayList<>();
    private final InTransit[] inTransit;
    private final boolean[] locked;

    // --- session de demande en cours ---
    private State state = State.IDLE;
    private long ts;
    private int a;
    private int b;
    private int stage;

    // --- observation ---
    private long requestsSent;
    private long tokensSent;
    private long meals;
    private final List<String> trace = new ArrayList<>();

    public TokenNode(int id, int n, Transport transport, LamportClock clock) {
        this.id = id;
        this.n = n;
        this.transport = transport;
        this.clock = clock;
        this.hasToken = new boolean[n];
        this.version = new long[n];
        this.inTransit = new InTransit[n];
        this.locked = new boolean[n];
        for (int k = 0; k < n; k++) {
            lastServed.add(new HashMap<>());
            pending.add(new HashMap<>());
        }
        this.hasToken[id] = true; // au départ, Pi détient le jeton de sa fourchette Fi
    }

    // ================= API côté philosophe =================

    /** Bloque jusqu'à détenir les jetons des fourchettes {@code x} et {@code y}. */
    public void acquire(int x, int y) throws InterruptedException {
        if (x == y || x < 0 || y < 0 || x >= n || y >= n) {
            throw new IllegalArgumentException("paire invalide : " + x + "," + y);
        }
        lock.lock();
        try {
            if (state != State.IDLE) {
                throw new IllegalStateException("une demande est déjà en cours");
            }
            a = Math.min(x, y);
            b = Math.max(x, y);
            ts = clock.tick();
            state = State.WAITING;
            stage = 1;
            pending.get(a).put(id, ts);
            trace("HUNGRY paire=(" + a + "," + b + ") ts=" + ts);
            broadcastRequest(a);
            dispatch(a);
            while (state != State.EATING) {
                changed.await();
            }
        } finally {
            lock.unlock();
        }
    }

    /** Fin du repas : les jetons vont directement au demandeur le plus prioritaire, s'il y en a un. */
    public void release() {
        lock.lock();
        try {
            if (state != State.EATING) {
                throw new IllegalStateException("pas en train de manger");
            }
            trace("EAT_END paire=(" + a + "," + b + ")");
            meals++;
            state = State.IDLE;
            locked[a] = false;
            locked[b] = false;
            dispatch(a);
            dispatch(b);
        } finally {
            lock.unlock();
        }
    }

    // ================= messages reçus =================

    public void onRequest(RequestMsg m) {
        lock.lock();
        try {
            clock.update(m.ts());
            int k = m.needed();
            if (m.requester() == id || k < 0 || k >= n) {
                return;
            }
            long served = lastServed.get(k).getOrDefault(m.requester(), 0L);
            if (m.ts() > served) {
                pending.get(k).merge(m.requester(), m.ts(), Math::max);
                trace("REQUEST_RECEIVED de P" + m.requester() + " ts=" + m.ts() + " fourchette=" + k);
            }
            dispatch(k);
        } finally {
            lock.unlock();
        }
    }

    public void onToken(TokenMsg m) {
        lock.lock();
        try {
            clock.update(m.lamport());
            int k = m.fork();
            if (m.version() <= version[k]) {
                trace("TOKEN_DUPLICATE fourchette=" + k + " v=" + m.version());
                return; // doublon (retransmission) : sans effet
            }
            version[k] = m.version();
            hasToken[k] = true;
            inTransit[k] = null; // si on avait un transfert en cours, il a manifestement abouti
            lastServed.set(k, new HashMap<>(m.lastServed()));
            trace("TOKEN_RECEIVED fourchette=" + k + " de P" + m.from() + " v=" + m.version());
            dispatch(k);
        } finally {
            lock.unlock();
        }
    }

    private void onTokenAck(int k, long v) {
        lock.lock();
        try {
            if (inTransit[k] != null && inTransit[k].version() == v) {
                inTransit[k] = null;
                trace("TOKEN_ACKED fourchette=" + k + " v=" + v);
            }
        } finally {
            lock.unlock();
        }
    }

    // ================= temporisation =================

    /** À appeler périodiquement : rediffuse la demande en cours et renvoie les jetons non acquittés. */
    public void retransmit() {
        lock.lock();
        try {
            if (state == State.WAITING) {
                broadcastRequest(stage == 1 ? a : b);
            }
            for (int k = 0; k < n; k++) {
                if (inTransit[k] != null) {
                    sendToken(k, inTransit[k]);
                }
            }
        } finally {
            lock.unlock();
        }
    }

    // ================= cœur du protocole =================

    /** Décide, pour la fourchette k, qui doit détenir son jeton. Appelé sous verrou. */
    private void dispatch(int k) {
        if (!hasToken[k] || locked[k]) {
            return;
        }
        int winner = -1;
        long winnerTs = Long.MAX_VALUE;
        for (Map.Entry<Integer, Long> e : pending.get(k).entrySet()) {
            int r = e.getKey();
            long t = e.getValue();
            if (t <= lastServed.get(k).getOrDefault(r, 0L)) {
                continue; // déjà servie
            }
            if (t < winnerTs || (t == winnerTs && r < winner)) { // ordre (ts, id)
                winner = r;
                winnerTs = t;
            }
        }
        if (winner == -1) {
            return; // personne ne demande : on garde le jeton au repos
        }
        if (winner == id) {
            takeForMyself(k, winnerTs);
        } else {
            giveAway(k, winner);
        }
    }

    private void takeForMyself(int k, long t) {
        lastServed.get(k).put(id, t);
        pending.get(k).remove(id);
        locked[k] = true;
        if (k == a && stage == 1) {
            stage = 2;
            pending.get(b).put(id, ts);
            trace("TOKEN_OBTAINED fourchette=" + a + " (1/2)");
            broadcastRequest(b);
            dispatch(b);
        } else if (k == b && stage == 2) {
            state = State.EATING;
            trace("EAT_START paire=(" + a + "," + b + ")");
            changed.signalAll();
        }
    }

    private void giveAway(int k, int to) {
        hasToken[k] = false;
        version[k]++;
        inTransit[k] = new InTransit(to, version[k], new HashMap<>(lastServed.get(k)));
        trace("TOKEN_SENT fourchette=" + k + " à P" + to + " v=" + version[k]);
        sendToken(k, inTransit[k]);
    }

    private void sendToken(int k, InTransit t) {
        tokensSent++;
        long v = t.version();
        transport.sendToken(t.to(), new TokenMsg(k, v, t.lastServed(), id, clock.tick()), () -> onTokenAck(k, v));
    }

    private void broadcastRequest(int needed) {
        RequestMsg m = new RequestMsg(id, ts, List.of(a, b), needed);
        for (int to = 0; to < n; to++) {
            if (to != id) {
                requestsSent++;
                transport.sendRequest(to, m);
            }
        }
    }

    // ================= observation =================

    public NodeState snapshot() {
        lock.lock();
        try {
            List<Integer> held = new ArrayList<>();
            List<Integer> moving = new ArrayList<>();
            Map<Integer, Map<Integer, Long>> pend = new TreeMap<>();
            for (int k = 0; k < n; k++) {
                if (hasToken[k]) {
                    held.add(k);
                }
                if (inTransit[k] != null) {
                    moving.add(k);
                }
                if (!pending.get(k).isEmpty()) {
                    pend.put(k, new TreeMap<>(pending.get(k)));
                }
            }
            return new NodeState(id, state.name(), held, moving, pend, requestsSent, tokensSent, meals);
        } finally {
            lock.unlock();
        }
    }

    public List<String> trace() {
        lock.lock();
        try {
            return new ArrayList<>(trace);
        } finally {
            lock.unlock();
        }
    }

    private void trace(String text) {
        if (trace.size() >= TRACE_LIMIT) {
            trace.remove(0);
        }
        trace.add("[L" + clock.current() + "] P" + id + " " + text);
    }

    public int id() {
        return id;
    }
}
