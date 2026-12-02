package fr.projet.philo.etape7.graph;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Générateurs reproductibles (graine) : Erdős–Rényi G(n, m), Barabási–Albert (loi de puissance), fichier d'arêtes. */
public final class GraphGenerator {

    private GraphGenerator() {
    }

    /** G(n, m) : m arêtes orientées tirées uniformément (boucles évitées, multi-arêtes possibles). Degrés ~ binomiaux. */
    public static Graph erdosRenyi(int n, long m, RandomGenerator random) {
        List<Graph.Edge> edges = new ArrayList<>((int) m);
        while (edges.size() < m) {
            int u = random.nextInt(n);
            int v = random.nextInt(n);
            if (u != v) {
                edges.add(new Graph.Edge(u, v));
            }
        }
        return new Graph(n, edges);
    }

    /**
     * Barabási–Albert : attachement préférentiel. Chaque nouveau sommet envoie {@code k} arêtes vers des sommets existants
     * choisis proportionnellement à leur degré ⇒ quelques « hubs » de très fort degré (loi de puissance) : c'est ce qui
     * crée le déséquilibre de charge étudié dans docs/performances.md.
     */
    public static Graph barabasiAlbert(int n, int k, RandomGenerator random) {
        List<Graph.Edge> edges = new ArrayList<>();
        List<Integer> targets = new ArrayList<>();      // un sommet apparaît autant de fois que son degré
        for (int i = 0; i <= k && i < n; i++) {
            for (int j = 0; j < i; j++) {
                edges.add(new Graph.Edge(i, j));
                targets.add(i);
                targets.add(j);
            }
        }
        for (int v = k + 1; v < n; v++) {
            java.util.Set<Integer> chosen = new java.util.HashSet<>();
            while (chosen.size() < k) {
                chosen.add(targets.get(random.nextInt(targets.size())));
            }
            for (int u : chosen) {
                edges.add(new Graph.Edge(v, u));
                targets.add(v);
                targets.add(u);
            }
        }
        return new Graph(n, edges);
    }

    /** Fichier texte : une arête « u v » par ligne ; # = commentaire. */
    public static Graph fromEdgeList(Path file) throws IOException {
        List<Graph.Edge> edges = new ArrayList<>();
        int max = -1;
        for (String line : Files.readAllLines(file)) {
            String t = line.strip();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] p = t.split("\\s+");
            int u = Integer.parseInt(p[0]);
            int v = Integer.parseInt(p[1]);
            edges.add(new Graph.Edge(u, v));
            max = Math.max(max, Math.max(u, v));
        }
        return new Graph(max + 1, edges);
    }
}
