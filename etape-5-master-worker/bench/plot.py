"""Graphiques du benchmark : temps, accélération (T_1 / T_p) et efficacité (accélération / p). Exécuté dans un conteneur."""
import sys
import pandas as pd
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

csv, out = sys.argv[1], sys.argv[2]
df = pd.read_csv(csv)
agg = df.groupby(["graph", "edges", "workers"]).distributedMs.median().reset_index()
for metric, title, ylabel in [("time", "Temps de calcul des degrés", "ms (médiane)"),
                              ("speedup", "Accélération S(p) = T(1) / T(p)", "accélération"),
                              ("efficiency", "Efficacité E(p) = S(p) / p", "efficacité")]:
    fig, axes = plt.subplots(1, 2, figsize=(11, 4), sharey=False)
    for ax, graph in zip(axes, ["er", "ba"]):
        sub = agg[agg.graph == graph]
        for edges, g in sub.groupby("edges"):
            g = g.sort_values("workers")
            t1 = g[g.workers == g.workers.min()].distributedMs.iloc[0]
            y = g.distributedMs if metric == "time" else (t1 / g.distributedMs if metric == "speedup"
                else t1 / g.distributedMs / (g.workers / g.workers.min()))
            ax.plot(g.workers, y, marker="o", label=f"{int(edges):,} arêtes")
        if metric == "speedup":
            ax.plot(sorted(sub.workers.unique()), sorted(sub.workers.unique()), "k--", alpha=.4, label="idéal")
        ax.set_title(f"{title} — {'Erdős–Rényi' if graph == 'er' else 'Barabási–Albert'}")
        ax.set_xlabel("workers"); ax.set_ylabel(ylabel); ax.set_xscale("log", base=2); ax.legend(); ax.grid(alpha=.3)
        if metric == "time":
            ax.set_yscale("log")
    fig.tight_layout(); fig.savefig(f"{out}/{metric}.png", dpi=120); plt.close(fig)
print("graphiques écrits dans", out)
