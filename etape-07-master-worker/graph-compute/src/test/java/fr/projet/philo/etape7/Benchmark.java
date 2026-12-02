package fr.projet.philo.etape7;

import fr.projet.philo.etape7.graph.Graph;
import fr.projet.philo.etape7.graph.GraphGenerator;
import fr.projet.philo.etape7.graph.Sequential;
import fr.projet.philo.etape7.master.HttpTaskTransport;
import fr.projet.philo.etape7.master.JobService;
import fr.projet.philo.etape7.master.WorkerRegistry;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * BENCHMARK du calcul des degrés : variation du nombre de workers (1, 2, 4, 8) et de la taille du graphe (10^4, 10^5, 10^6
 * arêtes), 1 échauffement + 3 mesures. De VRAIS workers Spring Boot (HTTP loopback, sérialisation JSON incluse) dans une
 * JVM. Écrit un CSV : {@code workers,edges,graph,run,distributedMs,sequentialMs}.
 * Usage : {@code Benchmark <sortie.csv> [arêtes séparées par des virgules] [workers séparés par des virgules]}
 */
public final class Benchmark {

    private Benchmark() {
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "bench/results.csv");
        int[] sizes = parse(args.length > 1 ? args[1] : "10000,100000,1000000");
        int[] workerCounts = parse(args.length > 2 ? args[2] : "1,2,4,8");
        int maxWorkers = java.util.Arrays.stream(workerCounts).max().orElse(1);

        List<ConfigurableApplicationContext> workers = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        for (int i = 0; i < maxWorkers; i++) {
            ConfigurableApplicationContext ctx = new SpringApplicationBuilder(GraphComputeApplication.class).run(
                    "--server.port=0", "--graph.role=WORKER", "--graph.worker-id=w" + i, "--graph.master-url=http://localhost:1",
                    "--graph.self-url=http://localhost:1", "--spring.jmx.enabled=false", "--spring.application.name=w" + i);
            workers.add(ctx);
            urls.add("http://localhost:" + ctx.getEnvironment().getProperty("local.server.port"));
        }
        Files.createDirectories(out.toAbsolutePath().getParent());
        try (PrintWriter csv = new PrintWriter(Files.newBufferedWriter(out))) {
            csv.println("workers,edges,graph,run,distributedMs,sequentialMs");
            for (String kind : List.of("er", "ba")) {
                for (int edges : sizes) {
                    Graph g = kind.equals("er") ? GraphGenerator.erdosRenyi(Math.max(10, edges / 5), edges, new Random(1))
                            : GraphGenerator.barabasiAlbert(Math.max(10, edges / 3), 3, new Random(1));
                    long seq = timeSequential(g);
                    for (int w : workerCounts) {
                        WorkerRegistry registry = new WorkerRegistry(Clock.systemUTC(), 600_000);
                        for (int i = 0; i < w; i++) {
                            registry.heartbeat("w" + i, urls.get(i));
                        }
                        try (HttpTaskTransport transport = new HttpTaskTransport(120_000);
                             JobService service = new JobService(registry, transport, 120_000, 120_000, 2)) {
                            for (int run = 0; run <= 3; run++) {       // run 0 = échauffement (non écrit)
                                long t0 = System.nanoTime();
                                service.degrees(service.create("degrees"), g, 2 * w);
                                long ms = (System.nanoTime() - t0) / 1_000_000;
                                if (run > 0) {
                                    csv.printf("%d,%d,%s,%d,%d,%d%n", w, g.edges(), kind, run, ms, seq);
                                    csv.flush();
                                }
                            }
                        }
                        System.out.printf("%s %d arêtes, %d workers : ok%n", kind, g.edges(), w);
                    }
                }
            }
        }
        workers.forEach(ConfigurableApplicationContext::close);
    }

    private static long timeSequential(Graph g) {
        Sequential.degrees(g);                               // échauffement
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            long t0 = System.nanoTime();
            Sequential.degrees(g);
            best = Math.min(best, (System.nanoTime() - t0) / 1_000_000);
        }
        return best;
    }

    private static int[] parse(String list) {
        return java.util.Arrays.stream(list.split(",")).mapToInt(Integer::parseInt).toArray();
    }
}
