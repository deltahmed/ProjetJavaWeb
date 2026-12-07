package fr.projet.philo.etape5.graph;

import fr.projet.philo.etape5.Task;
import java.util.ArrayList;
import java.util.List;

/**
 * PARTITIONNEMENT PAR SOMMET SOURCE, par hachage : le propriétaire du sommet v est {@code v mod P}.
 * <p>
 * Données envoyées à chaque worker : les sommets qu'il possède ET LEUR LISTE D'ADJACENCE SORTANTE COMPLÈTE (format CSR :
 * {@code vertices, offsets, targets}). Chaque arête (u→v) figure dans la liste de u uniquement, donc dans UNE seule
 * partition : pas de double comptage possible, même si v est possédé par un autre worker. Le degré sortant de u est exact
 * dans sa partition ; le degré entrant de v est la SOMME des comptes partiels de toutes les partitions.
 * <p>
 * Hachage plutôt que plages : dans un graphe Barabási–Albert les hubs ont de petits indices, des plages contiguës
 * mettraient tous les hubs dans la même partition.
 */
public final class Partitioner {

    private Partitioner() {
    }

    public static int owner(int vertex, int partitions) {
        return vertex % partitions;
    }

    /** Une tâche DEGREES par partition. */
    public static List<Task> degreeTasks(String jobId, Graph g, int partitions) {
        List<List<Integer>> owned = new ArrayList<>();
        for (int p = 0; p < partitions; p++) {
            owned.add(new ArrayList<>());
        }
        for (int v = 0; v < g.vertices(); v++) {
            owned.get(owner(v, partitions)).add(v);
        }
        List<Task> tasks = new ArrayList<>();
        for (int p = 0; p < partitions; p++) {
            tasks.add(csr(jobId, "deg-" + p, Task.Kind.DEGREES, owned.get(p), g));
        }
        return tasks;
    }

    /** Une tâche EXPAND par partition non vide de la frontière (la frontière est répartie par propriétaire). */
    public static List<Task> expandTasks(String jobId, int level, Graph g, List<Integer> frontier, int partitions) {
        List<List<Integer>> byOwner = new ArrayList<>();
        for (int p = 0; p < partitions; p++) {
            byOwner.add(new ArrayList<>());
        }
        for (int v : frontier) {
            byOwner.get(owner(v, partitions)).add(v);
        }
        List<Task> tasks = new ArrayList<>();
        for (int p = 0; p < partitions; p++) {
            if (!byOwner.get(p).isEmpty()) {
                tasks.add(csr(jobId, "lvl" + level + "-" + p, Task.Kind.EXPAND, byOwner.get(p), g));
            }
        }
        return tasks;
    }

    private static Task csr(String jobId, String taskId, Task.Kind kind, List<Integer> vertices, Graph g) {
        int[] vs = new int[vertices.size()];
        int[] offsets = new int[vs.length + 1];
        int total = 0;
        for (int i = 0; i < vs.length; i++) {
            vs[i] = vertices.get(i);
            total += g.neighbors(vs[i]).length;
            offsets[i + 1] = total;
        }
        int[] targets = new int[total];
        for (int i = 0; i < vs.length; i++) {
            int[] nb = g.neighbors(vs[i]);
            System.arraycopy(nb, 0, targets, offsets[i], nb.length);
        }
        return new Task(jobId, taskId, 1, kind, vs, offsets, targets);
    }
}
