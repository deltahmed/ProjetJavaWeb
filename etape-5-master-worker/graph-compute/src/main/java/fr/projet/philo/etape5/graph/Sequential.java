package fr.projet.philo.etape5.graph;

import java.util.ArrayDeque;
import java.util.Arrays;

/** Références SÉQUENTIELLES (vérité de comparaison pour les tests de correction). */
public final class Sequential {

    private Sequential() {
    }

    public record Degrees(int[] in, int[] out) {
    }

    public static Degrees degrees(Graph g) {
        int[] in = new int[g.vertices()];
        int[] out = new int[g.vertices()];
        for (int u = 0; u < g.vertices(); u++) {
            out[u] = g.neighbors(u).length;
            for (int v : g.neighbors(u)) {
                in[v]++;
            }
        }
        return new Degrees(in, out);
    }

    /** BFS classique : distance de s à t, ou -1 si t est inaccessible. */
    public static int distance(Graph g, int s, int t) {
        int[] dist = new int[g.vertices()];
        Arrays.fill(dist, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        dist[s] = 0;
        queue.add(s);
        while (!queue.isEmpty()) {
            int u = queue.poll();
            if (u == t) {
                return dist[u];
            }
            for (int v : g.neighbors(u)) {
                if (dist[v] < 0) {
                    dist[v] = dist[u] + 1;
                    queue.add(v);
                }
            }
        }
        return -1;
    }
}
