package fr.projet.philo.etape7.graph;

import java.util.ArrayList;
import java.util.List;

/**
 * Graphe ORIENTÉ en liste d'adjacence. Sommets 0..n-1, arêtes (u → v).
 * Immuable après construction : partageable sans verrou entre threads.
 */
public final class Graph {

    public record Edge(int from, int to) {
    }

    private final int n;
    private final List<int[]> out;
    private final long edgeCount;

    public Graph(int n, List<Edge> edges) {
        this.n = n;
        List<List<Integer>> tmp = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            tmp.add(new ArrayList<>());
        }
        for (Edge e : edges) {
            tmp.get(e.from()).add(e.to());
        }
        this.out = new ArrayList<>(n);
        for (List<Integer> l : tmp) {
            out.add(l.stream().mapToInt(Integer::intValue).toArray());
        }
        this.edgeCount = edges.size();
    }

    public int vertices() {
        return n;
    }

    public long edges() {
        return edgeCount;
    }

    public int[] neighbors(int v) {
        return out.get(v);
    }

    public List<Edge> edgeList() {
        List<Edge> list = new ArrayList<>();
        for (int u = 0; u < n; u++) {
            for (int v : out.get(u)) {
                list.add(new Edge(u, v));
            }
        }
        return list;
    }
}
