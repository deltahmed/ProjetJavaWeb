package fr.projet.philo.etape7.master;

import fr.projet.philo.etape7.Task;
import fr.projet.philo.etape7.TaskResult;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Envoi synchrone POST /api/tasks sur un thread virtuel ; le délai de lecture borne la durée d'une tentative. */
public class HttpTaskTransport implements TaskTransport, AutoCloseable {

    private final RestClient client;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public HttpTaskTransport(long readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout((int) readTimeoutMs);
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public CompletableFuture<TaskResult> submit(Task task, WorkerRegistry.Worker worker) {
        return CompletableFuture.supplyAsync(() -> client.post().uri(worker.url() + "/api/tasks").body(task).retrieve()
                .body(TaskResult.class), executor);
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
