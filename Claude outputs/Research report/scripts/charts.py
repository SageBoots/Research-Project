import json, re, sys
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.ticker import PercentFormatter

INK, INK2, MUTED, GRID = "#0b0b0b", "#52514e", "#898781", "#e1e0d9"
BLUE, ORANGE = "#2a78d6", "#eb6834"
plt.rcParams.update({"font.family": "DejaVu Sans", "font.size": 9, "axes.edgecolor": GRID, "axes.labelcolor": INK2,
    "xtick.color": INK2, "ytick.color": INK2, "axes.spines.top": False, "axes.spines.right": False, "svg.fonttype": "none",
    "pdf.fonttype": 42})
data = sys.argv[1]; out = sys.argv[2]
eta = json.load(open(f"{data}/eta.json"))

# 1. effect size by family: bar = family mean, dots = each measurement, dashed line = chance
fams = eta["families"]  # [name, mean, n] sorted desc
fams = fams[::-1]
fig, ax = plt.subplots(figsize=(6.3, 3.4))
for i, (name, mean, n) in enumerate(fams):
    ax.barh(i, mean, height=0.55, color=BLUE, zorder=2)
    members = [eta["eta"][j] for j in eta["eta"] if eta["family"][j] == name]
    ax.scatter(members, [i] * len(members), s=14, facecolor="white", edgecolor=INK, linewidth=0.8, zorder=3)
    ax.text(0.452, i, f"{100*mean:.1f}%", va="center", ha="left", color=INK, fontsize=8)
ax.axvline(0.0602, color=MUTED, linestyle=(0, (4, 3)), linewidth=1, zorder=1)
ax.text(0.0602, len(fams) - 0.35, "chance ≈ 6%", color=INK2, fontsize=8, ha="left", va="bottom")
ax.set_yticks(range(len(fams)), [f"{f[0]} ({f[2]})" for f in fams], fontsize=8.5)
ax.xaxis.set_major_formatter(PercentFormatter(1.0, decimals=0))
ax.set_xlim(0, 0.5); ax.set_xticks([0, 0.1, 0.2, 0.3, 0.4]); ax.set_xlabel("Effect size η²  (bar = family average, circle = one measurement)", fontsize=8.5)
ax.grid(axis="x", color=GRID, linewidth=0.6, zorder=0); ax.tick_params(length=0)
fig.tight_layout(); fig.savefig(f"{out}/eta_families.pdf"); plt.close(fig)

# 2. cross-validated accuracy against the shrinkage threshold
st = open(f"{data}/stats.txt").read()
rows = [(float(d), int(c), int(a)) for d, c, a in re.findall(r"DELTA ([\d.]+) correct (\d+) active (\d+)", st)]
fig, ax = plt.subplots(figsize=(6.3, 2.9))
xs = [r[0] for r in rows]; ys = [r[1] / 134 for r in rows]
ax.plot(xs, ys, color=BLUE, linewidth=2, marker="o", markersize=5, zorder=3)
for x, y, r in zip(xs, ys, rows):
    ax.annotate(f"{r[2]}", (x, y), textcoords="offset points", xytext=(0, 7), ha="center", fontsize=7.5, color=INK2)
for yv, lab in [(26 / 134, "always Utility (largest category) 19%"), (1 / 9, "random guess 11%")]:
    ax.axhline(yv, color=MUTED, linestyle=(0, (4, 3)), linewidth=1, zorder=1)
    ax.text(-0.1, yv + 0.008, lab, color=INK2, fontsize=7.5, ha="left", va="bottom")
ax.set_xlabel("Shrinkage threshold Δ (numbers above the points: measurements still active)")
ax.set_ylabel("Right first time")
ax.yaxis.set_major_formatter(PercentFormatter(1.0, decimals=0)); ax.set_ylim(0, 0.5); ax.set_xticks(xs, [f"{x:g}" for x in xs])
ax.grid(axis="y", color=GRID, linewidth=0.6, zorder=0); ax.tick_params(length=0)
fig.tight_layout(); fig.savefig(f"{out}/delta_accuracy.pdf"); plt.close(fig)

# 3. recall and precision per category (horizontal, so the category names have room)
per = re.findall(r"PERCAT (\S+)\s+n=(\d+) recall (\d+)/(\d+) precision (\d+)/(\d+)", st)
per = sorted(per, key=lambda r: int(r[1]))
fig, ax = plt.subplots(figsize=(6.3, 3.6))
h = 0.36
for i, (cat, n, tp, rn, tp2, pn) in enumerate(per):
    rec = int(tp) / int(rn); pre = int(tp2) / int(pn) if int(pn) else 0
    ax.barh(i + h / 2 + 0.01, rec, height=h, color=BLUE, zorder=2)
    ax.barh(i - h / 2 - 0.01, pre, height=h, color=ORANGE, zorder=2)
    ax.text(rec + 0.012, i + h / 2 + 0.01, f"{tp}/{rn}", va="center", fontsize=7, color=INK)
    ax.text(pre + 0.012, i - h / 2 - 0.01, f"{tp2}/{pn}", va="center", fontsize=7, color=INK2)
ax.set_yticks(range(len(per)), [f"{r[0]} (n={r[1]})" for r in per], fontsize=8.5)
ax.xaxis.set_major_formatter(PercentFormatter(1.0, decimals=0)); ax.set_xlim(0, 1.0)
ax.grid(axis="x", color=GRID, linewidth=0.6, zorder=0); ax.tick_params(length=0)
from matplotlib.patches import Patch
ax.legend(handles=[Patch(color=BLUE, label="Recall: share of its programs predicted as it"), Patch(color=ORANGE, label="Precision: share of its predictions that were right")],
          frameon=False, fontsize=8, loc="lower right")
fig.tight_layout(); fig.savefig(f"{out}/per_category.pdf"); plt.close(fig)
print("charts written")
