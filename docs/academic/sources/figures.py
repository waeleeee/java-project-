"""Draws the French charts of the report and slides from docs/evaluation/*.csv. Usage: python figures.py <output folder>"""
import csv
import sys
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch
from scipy.stats import beta

OUT = Path(sys.argv[1])
DATA = Path(__file__).resolve().parents[2] / "evaluation"
INK, SOFT, GRID, MAIN, LIGHT = "#14252b", "#5b6b70", "#dfe7e6", "#067d68", "#8dcabb"
ORANGE, BLUE, GREY = "#c2691c", "#3d6fb6", "#8a979b"
plt.rcParams.update({"font.family": ["Segoe UI", "Arial"], "font.size": 11, "text.color": INK, "axes.labelcolor": SOFT,
                     "xtick.color": SOFT, "ytick.color": SOFT, "axes.edgecolor": GRID, "axes.spines.top": False,
                     "axes.spines.right": False, "axes.grid": True, "grid.color": GRID, "axes.axisbelow": True})


def rows(name):
    with open(DATA / name, encoding="utf-8") as f:
        return list(csv.DictReader(f))


def percent(axis):
    axis.set_major_formatter(lambda v, _: f"{v:.0f} %")


def save(fig, name):
    fig.savefig(OUT / f"{name}.png", dpi=200, facecolor="white", bbox_inches="tight", pad_inches=0.12)
    plt.close(fig)


def ranking(suffix=""):
    data = rows("causes_test.csv")
    fig, ax = plt.subplots(figsize=(8, 4.3))
    for method, label, colour, width, shift in (("frequency", "Cause la plus fréquente", GREY, 2, 0),
                                                ("similar_cases", "5 cas similaires", BLUE, 2, 0),
                                                ("certainty_factors", "Facteurs de certitude", ORANGE, 2, -1.0),
                                                ("bayes", "Modèle retenu", MAIN, 3, 1.0)):
        points = [(int(r["solved_cases"]), 100 * float(r["top1"])) for r in data if r["method"] == method]
        ax.plot(*zip(*points), color=colour, lw=width, marker="o", ms=5)
        ax.text(215, points[-1][1] + shift * (1.4 if suffix else 1), f"{label} ({points[-1][1]:.1f} %)".replace(".", ","), color=colour, va="center",
                fontweight="bold" if method == "bayes" else "normal")
    ax.axvline(10, color=SOFT, lw=1, ls=":")
    ax.text(10.4, 31.2, "seuil : 10 cas", color=SOFT, fontsize=10)
    ax.set_xscale("log")
    ax.set_xticks([3, 5, 10, 20, 30, 50, 100, 200], ["3", "5", "10", "20", "30", "50", "100", "200"])
    ax.minorticks_off()
    ax.set_xlim(2.8, 205)
    ax.set_ylim(30, 70)
    percent(ax.yaxis)
    ax.set_xlabel("Nombre de cas résolus utilisés pour l'apprentissage (échelle logarithmique)")
    ax.set_ylabel("Première suggestion correcte")
    save(fig, "classement" + suffix)


def calibration():
    data = [r for r in rows("calibration.csv") if r["method"] == "bayes"]
    fig, axes = plt.subplots(1, 3, figsize=(9.4, 3.5), sharey=True)
    for ax, size in zip(axes, ("10", "50", "200")):
        points = [(100 * float(r["mean_score"]), 100 * float(r["observed_share"])) for r in data if r["solved_cases"] == size]
        ax.plot([0, 100], [0, 100], color=GREY, lw=1.2, ls="--")
        ax.plot(*zip(*points), color=MAIN, lw=2.5, marker="o", ms=5)
        ax.set_title(f"{size} cas résolus", fontsize=12, fontweight="bold", color=INK)
        ax.set_xlim(0, 100)
        ax.set_ylim(0, 100)
        ax.set_xticks([0, 50, 100])
        ax.set_aspect("equal")
        percent(ax.xaxis)
        percent(ax.yaxis)
    axes[0].text(8, 84, "idéal", color=SOFT, fontsize=10)
    axes[0].annotate("", (80, 80), (30, 84), arrowprops={"arrowstyle": "-", "color": GREY, "lw": 0.8})
    axes[1].set_xlabel("Probabilité affichée par le modèle")
    axes[0].set_ylabel("Fréquence réellement observée")
    save(fig, "calibration")


def intervals(suffix=""):
    cases = [("Aucune réparation", 0, 0, 0), ("1 succès", 1, 0, 0), ("3 succès", 3, 0, 0),
             ("6 complets, 3 partiels, 1 échec", 6, 3, 1), ("5 succès, 5 échecs", 5, 0, 5),
             ("18 succès, 2 échecs", 18, 0, 2), ("45 succès, 5 échecs", 45, 0, 5)]
    fig, ax = plt.subplots(figsize=(8, 3.9))
    for i, (_, full, partial, failed) in enumerate(cases):
        total = full + partial + failed
        posterior = beta(full + 1, total + 1 - full)
        low, high, mean = 100 * posterior.ppf(0.025), 100 * posterior.ppf(0.975), 100 * (full + 1) / (total + 2)
        ax.plot([low, high], [i, i], color=LIGHT, lw=9, solid_capstyle="round")
        ax.plot([mean], [i], "o", color=MAIN, ms=8)
        mean, low, high = (int(v + 0.5) for v in (mean, low, high))
        ax.text(108, i, f"{mean} %  ({low} à {high} %)", va="center", color=INK)
    ax.set_yticks(range(len(cases)), [c[0] for c in cases], color=INK)
    ax.invert_yaxis()
    ax.set_xlim(0, 104)
    ax.set_xticks([0, 25, 50, 75, 100])
    percent(ax.xaxis)
    ax.grid(axis="y", visible=False)
    ax.set_xlabel("Taux de succès complet estimé (point) et intervalle crédible à 95 % (barre)")
    save(fig, "intervalles" + suffix)


def coverage():
    data = rows("reliability.csv")
    x = range(len(data))
    fig, ax = plt.subplots(figsize=(8, 3.6))
    ax.axhline(95, color=GREY, lw=1.2, ls="--")
    for column, label, colour, offset in (("coverage", "Réparations indépendantes", MAIN, 1.0),
                                          ("coverage_dependent", "Réparations groupées par machine", ORANGE, 0)):
        values = [100 * float(r[column]) for r in data]
        ax.plot(x, values, color=colour, lw=2.5, marker="o", ms=5)
        ax.text(len(data) - 0.85, values[-1] + offset, f"{label}", color=colour, va="center")
    ax.set_xticks(x, [r["repairs"] for r in data])
    ax.set_xlim(-0.2, len(data) - 0.9)
    ax.set_ylim(80, 100)
    ax.set_yticks([80, 85, 90, 95, 100])
    percent(ax.yaxis)
    ax.set_xlabel("Nombre de réparations validées")
    ax.set_ylabel("Intervalles contenant\nle taux réel")
    save(fig, "couverture")


def box(ax, x, y, w, h, title, text="", fill="white", edge=MAIN, colour=INK, size=10.5):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle="round,pad=0,rounding_size=0.9", fc=fill, ec=edge, lw=1.4))
    ax.text(x + w / 2, y + h / 2 + (1.5 if text else 0), title, ha="center", va="center", fontweight="bold", color=colour,
            fontsize=size)
    if text:
        ax.text(x + w / 2, y + h / 2 - 1.9, text, ha="center", va="center", color=colour, fontsize=size - 1.5)


def arrow(ax, start, end, text="", dx=0, dy=1.2, colour=SOFT, ha="center"):
    ax.annotate("", end, start, arrowprops={"arrowstyle": "-|>", "color": colour, "lw": 1.5, "shrinkA": 2, "shrinkB": 2})
    if text:
        ax.text((start[0] + end[0]) / 2 + dx, (start[1] + end[1]) / 2 + dy, text, ha=ha, va="center", fontsize=9, color=SOFT)


def canvas(w, h, size):
    fig, ax = plt.subplots(figsize=size)
    ax.set_xlim(0, w)
    ax.set_ylim(0, h)
    ax.axis("off")
    return fig, ax


def architecture():
    fig, ax = canvas(100, 58, (8.6, 5))
    box(ax, 2, 46, 20, 9, "Navigateur", "HTML, CSS, JS")
    box(ax, 36, 46, 28, 9, "AuthFilter", "session, rôle, jeton CSRF")
    box(ax, 76, 46, 22, 9, "Vues JSP", "présentation seule")
    box(ax, 36, 31, 28, 9, "controller", "servlets : HTTP et droits")
    box(ax, 36, 16, 28, 9, "service", "règles métier, transactions")
    box(ax, 76, 16, 22, 9, "knowledge", "calculs purs, sans base", fill="#e6f4f0")
    box(ax, 36, 1, 28, 9, "repository", "JPA / Hibernate")
    box(ax, 2, 1, 22, 9, "PostgreSQL", "contraintes, triggers", fill="#e6f4f0")
    arrow(ax, (22, 50.5), (36, 50.5), "requête", dy=1.6)
    arrow(ax, (50, 46), (50, 40))
    arrow(ax, (50, 31), (50, 25))
    arrow(ax, (50, 16), (50, 10))
    arrow(ax, (36, 5.5), (24, 5.5), "SQL", dy=1.6)
    arrow(ax, (64, 20.5), (76, 20.5), "preuves", dy=1.6)
    arrow(ax, (64, 36), (82, 46), "données", dx=-3.5, dy=2)
    save(fig, "architecture")


def evidence():
    fig, ax = canvas(100, 62, (8.8, 5.5))
    box(ax, 32, 52, 36, 8, "Réparation terminée", "ne prouve encore rien", fill="#f3f7f6", edge=SOFT)
    box(ax, 1, 34, 27, 9, "Contrôle du technicien", "« partiel » ou « non résolu »")
    box(ax, 36, 34, 28, 9, "Période d'observation", "durée fixée par type de machine")
    box(ax, 73, 34, 26, 9, "Retour signalé", "résultat « contesté »", edge=ORANGE)
    box(ax, 1, 3, 27, 10, "Échec / succès partiel", "compté", fill="#e6f4f0")
    box(ax, 32, 3, 17, 10, "Succès complet", "compté", fill="#e6f4f0")
    box(ax, 53, 3, 17, 10, "Non confirmé", "non compté", fill="#f3f4f4", edge=GREY)
    box(ax, 74, 3, 25, 10, "Problème revenu", "compté comme échec", fill="#fbeee3", edge=ORANGE)
    arrow(ax, (40, 52), (16, 43))
    arrow(ax, (50, 52), (50, 43))
    arrow(ax, (64, 38.5), (73, 38.5))
    arrow(ax, (14.5, 34), (14.5, 13))
    arrow(ax, (46, 34), (41, 13), "confirmation du\ndemandeur ou\nmesure", dx=-1.2, dy=0, ha="right")
    arrow(ax, (54, 34), (60.5, 13), "silence", dx=1.2, dy=0, ha="left")
    arrow(ax, (86, 34), (86, 13), "décision :\nmême panne\npendant la période", dx=-1.2, dy=0, ha="right")
    save(fig, "validation")


def layers():
    fig, ax = canvas(100, 24, (8.8, 2.3))
    for i, (title, text, fill) in enumerate((("Faits", "symptômes, causes,\nréparations, retours", "white"),
                                             ("Preuves", "décisions validées :\nles seules comptées", "#e6f4f0"),
                                             ("Connaissances", "fiabilité, causes probables :\ncalculées à la lecture", "#c9e6de"))):
        x = 1 + i * 35.5
        ax.add_patch(FancyBboxPatch((x, 3), 27, 18, boxstyle="round,pad=0,rounding_size=1.2", fc=fill, ec=MAIN, lw=1.4))
        ax.text(x + 13.5, 16.2, title, ha="center", va="center", fontweight="bold", fontsize=13)
        ax.text(x + 13.5, 8.8, text, ha="center", va="center", fontsize=10.5, color=SOFT)
    arrow(ax, (28.4, 12), (36.2, 12), "validation", dy=2.2)
    arrow(ax, (63.9, 12), (71.7, 12), "calcul", dy=2.2)
    save(fig, "couches")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for draw in (ranking, calibration, intervals, coverage, architecture, evidence, layers):
        draw()
    plt.rcParams["font.size"] = 14  # larger text for the slides
    ranking("_diapo")
    intervals("_diapo")
