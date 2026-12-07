package fr.projet.philo.etape5.worker;

import fr.projet.philo.etape5.Task;
import fr.projet.philo.etape5.TaskResult;
import java.util.Arrays;

/** Calcul PUR d'une tâche (sans réseau ni état) : testable seul, identique sur tous les workers. */
public final class WorkerComputation {

    private WorkerComputation() {
    }

    public static TaskResult run(Task task, String workerId) {
        long start = System.nanoTime();
        int[] targets = task.targets().clone();
        Arrays.sort(targets);                                        // comptage par tri : pas de boxing, pas de HashMap
        int distinct = 0;
        for (int i = 0; i < targets.length; i++) {
            if (i == 0 || targets[i] != targets[i - 1]) {
                distinct++;
            }
        }
        int[] tv = new int[distinct];
        int[] tc = new int[distinct];
        int idx = -1;
        for (int i = 0; i < targets.length; i++) {
            if (i == 0 || targets[i] != targets[i - 1]) {
                idx++;
                tv[idx] = targets[i];
            }
            tc[idx]++;
        }
        int[] out = new int[0];
        int[] vertices = new int[0];
        if (task.kind() == Task.Kind.DEGREES) {
            vertices = task.vertices();
            out = new int[vertices.length];
            for (int i = 0; i < vertices.length; i++) {
                out[i] = task.offsets()[i + 1] - task.offsets()[i];
            }
        }
        return new TaskResult(task.jobId(), task.taskId(), task.attempt(), workerId, vertices, out, tv, tc,
                (System.nanoTime() - start) / 1_000_000);
    }
}
