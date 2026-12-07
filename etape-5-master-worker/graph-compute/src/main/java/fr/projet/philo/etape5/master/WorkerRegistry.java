package fr.projet.philo.etape5.master;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Registre des workers alimenté par leurs HEARTBEATS. Un worker silencieux depuis plus de {@code timeoutMs} est
 * considéré mort (détection par timeout : on ne peut pas distinguer « mort » de « lent » dans un système asynchrone).
 */
public class WorkerRegistry {

    public record Worker(String id, String url, long lastSeenMillis, int inflight) {
    }

    private static final class Entry {
        final String url;
        volatile long lastSeen;
        final AtomicInteger inflight = new AtomicInteger();

        Entry(String url, long lastSeen) {
            this.url = url;
            this.lastSeen = lastSeen;
        }
    }

    private final Map<String, Entry> workers = new ConcurrentHashMap<>();
    private final Clock clock;
    private final long timeoutMs;

    public WorkerRegistry(Clock clock, long timeoutMs) {
        this.clock = clock;
        this.timeoutMs = timeoutMs;
    }

    public void heartbeat(String id, String url) {
        workers.compute(id, (k, e) -> {
            if (e == null || !e.url.equals(url)) {
                return new Entry(url, clock.millis());
            }
            e.lastSeen = clock.millis();
            return e;
        });
    }

    public List<Worker> alive() {
        long now = clock.millis();
        List<Worker> list = new ArrayList<>();
        workers.forEach((id, e) -> {
            if (now - e.lastSeen <= timeoutMs) {
                list.add(new Worker(id, e.url, e.lastSeen, e.inflight.get()));
            }
        });
        list.sort(Comparator.comparing(Worker::id));
        return list;
    }

    /** Le worker vivant le moins chargé, en évitant ceux de {@code avoid} si possible. */
    public Worker pick(java.util.Set<String> avoid) {
        List<Worker> alive = alive();
        if (alive.isEmpty()) {
            return null;
        }
        List<Worker> candidates = alive.stream().filter(w -> !avoid.contains(w.id())).toList();
        if (candidates.isEmpty()) {
            candidates = alive;
        }
        return candidates.stream().min(Comparator.comparingInt(Worker::inflight).thenComparing(Worker::id)).orElseThrow();
    }

    public void started(String id) {
        Entry e = workers.get(id);
        if (e != null) {
            e.inflight.incrementAndGet();
        }
    }

    public void finished(String id) {
        Entry e = workers.get(id);
        if (e != null) {
            e.inflight.decrementAndGet();
        }
    }
}
