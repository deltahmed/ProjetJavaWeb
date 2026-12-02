package fr.projet.philo.etape7.master;

import fr.projet.philo.etape7.Task;
import fr.projet.philo.etape7.TaskResult;
import java.util.concurrent.CompletableFuture;

/**
 * Comment une tâche part vers un worker. HTTP ici (étape 7) ; Kafka à l'étape 8 (topics graph-tasks / graph-results,
 * le groupe de consommateurs choisit le worker : le paramètre {@code worker} est alors ignoré).
 */
public interface TaskTransport {

    CompletableFuture<TaskResult> submit(Task task, WorkerRegistry.Worker worker);
}
