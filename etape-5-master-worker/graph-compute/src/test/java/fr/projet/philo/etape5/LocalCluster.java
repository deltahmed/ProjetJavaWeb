package fr.projet.philo.etape5;

import fr.projet.philo.etape5.master.JobService;
import fr.projet.philo.etape5.master.TaskTransport;
import fr.projet.philo.etape5.master.WorkerRegistry;
import fr.projet.philo.etape5.worker.WorkerComputation;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

/** Master + workers EN MÉMOIRE (transport simulé) avec pannes pilotables par worker : mort, lent, erreur. */
final class LocalCluster implements AutoCloseable {

    final WorkerRegistry registry = new WorkerRegistry(Clock.systemUTC(), 600_000);
    final Map<String, Boolean> dead = new ConcurrentHashMap<>();
    final Map<String, Long> delay = new ConcurrentHashMap<>();
    final Map<String, AtomicInteger> executed = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
    final JobService service;

    LocalCluster(int workers, long taskTimeoutMs, long speculativeMs, int maxAttempts) {
        for (int i = 0; i < workers; i++) {
            registry.heartbeat("w" + i, "http://w" + i);
            executed.put("w" + i, new AtomicInteger());
        }
        TaskTransport transport = (task, worker) -> CompletableFuture.supplyAsync(() -> {
            try {
                if (dead.getOrDefault(worker.id(), false)) {
                    Thread.sleep(60_000);                         // worker tué : ne répond jamais (le timeout tranchera)
                }
                Thread.sleep(delay.getOrDefault(worker.id(), 0L));
                executed.get(worker.id()).incrementAndGet();
                return WorkerComputation.run(task, worker.id());
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }, pool);
        this.service = new JobService(registry, transport, taskTimeoutMs, speculativeMs, maxAttempts);
    }

    @Override
    public void close() {
        service.close();
        pool.shutdownNow();
    }
}
