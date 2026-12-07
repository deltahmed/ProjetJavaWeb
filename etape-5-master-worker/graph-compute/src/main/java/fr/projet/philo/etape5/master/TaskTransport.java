package fr.projet.philo.etape5.master;

import fr.projet.philo.etape5.Task;
import fr.projet.philo.etape5.TaskResult;
import java.util.concurrent.CompletableFuture;

/**
 * Comment une tâche part vers un worker. HTTP ici (étape 5) ; Kafka à l'étape 6 (topics graph-tasks / graph-results,
 * le groupe de consommateurs choisit le worker : le paramètre {@code worker} est alors ignoré).
 */
public interface TaskTransport {

    CompletableFuture<TaskResult> submit(Task task, WorkerRegistry.Worker worker);
}
