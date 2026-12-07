package fr.projet.philo.etape7.master;

import fr.projet.philo.etape7.Task;
import fr.projet.philo.etape7.TaskResult;
import fr.projet.philo.etape7.graph.Graph;
import fr.projet.philo.etape7.graph.GraphSpec;
import fr.projet.philo.etape7.graph.Partitioner;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Le MASTER : découpe le graphe, crée les tâches, les distribue, agrège.
 * <p>
 * Tolérance aux pannes (comme MapReduce) :
 * <ul>
 *   <li><b>timeout par tâche</b> : une tentative qui dépasse {@code taskTimeoutMs} est abandonnée ;</li>
 *   <li><b>relance sur un autre worker</b> (jusqu'à {@code maxAttempts}), le worker en échec est évité ;</li>
 *   <li><b>exécution spéculative</b> : une tâche encore sans résultat après {@code speculativeAfterMs} est AUSSI lancée sur
 *       un autre worker ; le premier résultat gagne ;</li>
 *   <li><b>idempotence</b> : le premier résultat d'un {@code taskId} gagne ; les doublons tardifs sont ignorés (comptés).</li>
 * </ul>
 */
public class JobService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    public static final class Job {
        public final String id;
        public final String kind;
        public volatile String status = "RUNNING";
        public volatile String error;
        public final AtomicInteger tasksTotal = new AtomicInteger();
        public final AtomicInteger tasksDone = new AtomicInteger();
        public final AtomicInteger retries = new AtomicInteger();
        public final AtomicInteger speculative = new AtomicInteger();
        public final AtomicInteger lateDuplicates = new AtomicInteger();
        public final AtomicLong tasksSent = new AtomicLong();
        public volatile Map<String, Object> result = Map.of();
        public final long startedMillis = System.currentTimeMillis();
        public volatile long finishedMillis;

        Job(String id, String kind) {
            this.id = id;
            this.kind = kind;
        }
    }

    private final WorkerRegistry registry;
    private final TaskTransport transport;
    private final long taskTimeoutMs;
    private final long speculativeAfterMs;
    private final int maxAttempts;
    private final Map<String, Job> jobs = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicInteger sequence = new AtomicInteger();

    public JobService(WorkerRegistry registry, TaskTransport transport, long taskTimeoutMs, long speculativeAfterMs, int maxAttempts) {
        this.registry = registry;
        this.transport = transport;
        this.taskTimeoutMs = taskTimeoutMs;
        this.speculativeAfterMs = speculativeAfterMs;
        this.maxAttempts = maxAttempts;
    }

    public Job get(String id) {
        return jobs.get(id);
    }

    public List<Job> all() {
        return new ArrayList<>(jobs.values());
    }

    // ------------------------------------------------------------------ degrés

    /** Crée un job sans le lancer (comptabilité des tâches) : utile aux appels synchrones et aux tests. */
    public Job create(String kind) {
        Job job = new Job("job-" + sequence.incrementAndGet(), kind);
        jobs.put(job.id, job);
        return job;
    }

    public Job startDegrees(GraphSpec spec, int partitions) {
        Job job = create("degrees");
        executor.submit(() -> guard(job, () -> job.result = degrees(job, spec.build(), partitions)));
        return job;
    }

    /** Calcul des degrés entrant et sortant : synchrone, utilisable directement par les tests et le benchmark. */
    public Map<String, Object> degrees(Job job, Graph g, int partitions) throws Exception {
        List<Task> tasks = Partitioner.degreeTasks(job.id, g, partitions);
        job.tasksTotal.addAndGet(tasks.size());
        List<TaskResult> results = runAll(job, tasks);
        int[] in = new int[g.vertices()];
        int[] out = new int[g.vertices()];
        boolean[] seen = new boolean[g.vertices()];
        for (TaskResult r : results) {
            for (int i = 0; i < r.vertices().length; i++) {
                if (seen[r.vertices()[i]]) {
                    throw new IllegalStateException("sommet compté deux fois : " + r.vertices()[i]);   // jamais : un seul propriétaire
                }
                seen[r.vertices()[i]] = true;
                out[r.vertices()[i]] = r.outDegrees()[i];
            }
            for (int i = 0; i < r.targetVertices().length; i++) {
                in[r.targetVertices()[i]] += r.targetCounts()[i];             // somme des comptes partiels
            }
        }
        long maxIn = 0;
        long maxOut = 0;
        for (int v = 0; v < g.vertices(); v++) {
            maxIn = Math.max(maxIn, in[v]);
            maxOut = Math.max(maxOut, out[v]);
        }
        this.lastDegrees = new int[][] {in, out};
        return Map.of("vertices", g.vertices(), "edges", g.edges(), "maxInDegree", maxIn, "maxOutDegree", maxOut,
                "sumInDegree", java.util.Arrays.stream(in).asLongStream().sum());
    }

    /** Dernier résultat complet (tableaux), pour la vérification par les tests. */
    private volatile int[][] lastDegrees;

    public int[][] lastDegrees() {
        return lastDegrees;
    }

    // ------------------------------------------------------------------ accessibilité (BFS par niveaux, modèle BSP)

    public Job startReach(GraphSpec spec, int s, int t, int partitions) {
        Job job = create("reach");
        executor.submit(() -> guard(job, () -> job.result = reach(job, spec.build(), s, t, partitions)));
        return job;
    }

    /**
     * BFS parallèle synchrone par niveaux. À chaque SUPER-ÉTAPE : le master répartit la frontière par propriétaire, les
     * workers renvoient les voisins, le master fusionne avec l'ensemble des visités (BARRIÈRE : on attend tous les workers
     * avant le niveau suivant). Arrêt dès que t est atteint ou que la frontière est vide.
     * Nombre de super-étapes = distance(s,t) (ou l'excentricité de s si t est inaccessible).
     */
    public Map<String, Object> reach(Job job, Graph g, int s, int t, int partitions) throws Exception {
        Set<Integer> visited = new HashSet<>();
        List<Integer> frontier = List.of(s);
        visited.add(s);
        int level = 0;
        long messages = 0;
        if (s == t) {
            return Map.of("reachable", true, "distance", 0, "supersteps", 0, "tasks", 0L, "visited", 1);
        }
        while (!frontier.isEmpty()) {
            level++;
            List<Task> tasks = Partitioner.expandTasks(job.id, level, g, frontier, partitions);
            job.tasksTotal.addAndGet(tasks.size());
            messages += tasks.size();
            List<Integer> next = new ArrayList<>();
            for (TaskResult r : runAll(job, tasks)) {
                for (int v : r.targetVertices()) {
                    if (visited.add(v)) {
                        next.add(v);
                    }
                }
            }
            if (visited.contains(t)) {
                return Map.of("reachable", true, "distance", level, "supersteps", level, "tasks", messages,
                        "visited", visited.size());
            }
            frontier = next;
        }
        return Map.of("reachable", false, "distance", -1, "supersteps", level, "tasks", messages, "visited", visited.size());
    }

    // ------------------------------------------------------------------ exécution fiable d'un lot de tâches

    List<TaskResult> runAll(Job job, List<Task> tasks) throws Exception {
        List<CompletableFuture<TaskResult>> futures = new ArrayList<>();
        for (Task task : tasks) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return runReliably(job, task);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }, executor));
        }
        List<TaskResult> results = new ArrayList<>();
        for (CompletableFuture<TaskResult> f : futures) {
            try {
                results.add(f.get());
            } catch (ExecutionException e) {
                throw new IllegalStateException("tâche en échec : " + e.getCause().getMessage(), e.getCause());
            }
        }
        job.tasksDone.addAndGet(tasks.size());
        return results;
    }

    /** Une tâche logique : tentatives successives et spéculatives, le premier résultat gagne. */
    TaskResult runReliably(Job job, Task task) throws Exception {
        CompletableFuture<TaskResult> winner = new CompletableFuture<>();
        Set<String> tried = new HashSet<>();
        List<CompletableFuture<TaskResult>> attempts = new ArrayList<>();
        int attempt = 0;
        long lastLaunch = 0;
        long giveUpAt = System.currentTimeMillis() + taskTimeoutMs * (maxAttempts + 1L);
        while (!winner.isDone()) {
            // « en échec » = terminée par une exception ou un timeout ; une tentative réussie va compléter `winner` aussitôt
            boolean allFailed = attempts.stream().allMatch(CompletableFuture::isCompletedExceptionally);
            boolean slow = !attempts.isEmpty() && !allFailed && System.currentTimeMillis() - lastLaunch > speculativeAfterMs;
            if (allFailed || slow) {
                if (attempt >= maxAttempts) {
                    if (allFailed) {
                        throw new IllegalStateException("tâche " + task.taskId() + " abandonnée après " + attempt + " tentatives");
                    }
                } else {
                    WorkerRegistry.Worker worker = registry.pick(tried);
                    if (worker == null) {
                        if (System.currentTimeMillis() > giveUpAt) {
                            throw new IllegalStateException("aucun worker disponible pour " + task.taskId());
                        }
                        Thread.sleep(100);                                        // attendre un heartbeat
                        continue;
                    }
                    attempt++;
                    if (attempt > 1) {
                        (slow ? job.speculative : job.retries).incrementAndGet();
                    }
                    tried.add(worker.id());
                    lastLaunch = System.currentTimeMillis();
                    job.tasksSent.incrementAndGet();
                    registry.started(worker.id());
                    CompletableFuture<TaskResult> f = transport.submit(task.withAttempt(attempt), worker)
                            .orTimeout(taskTimeoutMs, TimeUnit.MILLISECONDS);
                    attempts.add(f);
                    f.whenComplete((r, e) -> {
                        registry.finished(worker.id());
                        if (e == null && r != null) {
                            if (!winner.complete(r)) {
                                job.lateDuplicates.incrementAndGet();             // doublon tardif : ignoré (idempotence)
                            }
                        } else {
                            log.warn("tâche {} échouée sur {} : {}", task.taskId(), worker.id(),
                                    e instanceof TimeoutException ? "timeout" : String.valueOf(e));
                        }
                    });
                }
            }
            try {
                winner.get(20, TimeUnit.MILLISECONDS);
            } catch (TimeoutException ignored) {
                // on reboucle : vérifier échec ou lenteur
            }
        }
        return winner.get();
    }

    private void guard(Job job, ThrowingRunnable body) {
        try {
            body.run();
            job.status = "DONE";
        } catch (Exception e) {
            job.status = "FAILED";
            job.error = String.valueOf(e.getMessage());
            log.error("job {} en échec", job.id, e);
        } finally {
            job.finishedMillis = System.currentTimeMillis();
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
