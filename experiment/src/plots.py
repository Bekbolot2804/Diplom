"""
Генерация графиков для сравнительного эксперимента.

Выходные файлы (в results/):
  roc_curves.png         — ROC-кривые всех моделей на одном графике
  confusion_matrices.png — сетка confusion matrix (по одной на модель)
  metrics_bars.png       — столбчатые диаграммы F1/Precision/Recall/ROC-AUC
  latency_distribution.png — p50/p95/p99 latency (только supervised ML)
  throughput_vs_batch.png  — TPS как функция размера батча (все модели)
"""
from __future__ import annotations

import os
from typing import Any

import matplotlib
matplotlib.use("Agg")   # без дисплея (Docker / WSL headless)
import matplotlib.pyplot as plt
import numpy as np
from sklearn.metrics import roc_curve, auc

COLORS = ["#2196F3", "#4CAF50", "#FF9800", "#9C27B0"]
BATCH_SIZES = [100, 1_000, 10_000, 100_000]


def _out(results_dir: str, name: str) -> str:
    os.makedirs(results_dir, exist_ok=True)
    return os.path.join(results_dir, name)


def plot_roc_curves(results: list[dict[str, Any]], y_test: np.ndarray, results_dir: str) -> None:
    fig, ax = plt.subplots(figsize=(7, 6))
    for i, r in enumerate(results):
        proba = r.get("y_proba")
        if proba is None:
            continue
        y_scores = np.array(proba)
        fpr, tpr, _ = roc_curve(y_test, y_scores)
        roc_auc = auc(fpr, tpr)
        ax.plot(fpr, tpr, color=COLORS[i % len(COLORS)],
                label=f"{r['model_name']} (AUC={roc_auc:.3f})", lw=2)
    ax.plot([0, 1], [0, 1], "k--", lw=1, label="Случайный классификатор")
    ax.set_xlabel("False Positive Rate")
    ax.set_ylabel("True Positive Rate")
    ax.set_title("ROC-кривые моделей антифрода")
    ax.legend(loc="lower right")
    ax.grid(alpha=0.3)
    fig.tight_layout()
    path = _out(results_dir, "roc_curves.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    print(f"[plots] Сохранено: {path}")


def plot_confusion_matrices(results: list[dict[str, Any]], results_dir: str) -> None:
    n = len(results)
    fig, axes = plt.subplots(1, n, figsize=(4 * n, 4))
    if n == 1:
        axes = [axes]
    for ax, r in zip(axes, results):
        cm = np.array(r.get("confusion_matrix", [[0, 0], [0, 0]]))
        im = ax.imshow(cm, cmap="Blues")
        ax.set_title(r["model_name"], fontsize=11)
        ax.set_xlabel("Предсказано")
        ax.set_ylabel("Реально")
        ax.set_xticks([0, 1]); ax.set_xticklabels(["Легит.", "Фрод"])
        ax.set_yticks([0, 1]); ax.set_yticklabels(["Легит.", "Фрод"])
        for i in range(2):
            for j in range(2):
                ax.text(j, i, str(cm[i, j]), ha="center", va="center",
                        color="white" if cm[i, j] > cm.max() / 2 else "black", fontsize=13)
        fig.colorbar(im, ax=ax, fraction=0.046)
    fig.suptitle("Confusion Matrices", fontsize=13, y=1.02)
    fig.tight_layout()
    path = _out(results_dir, "confusion_matrices.png")
    fig.savefig(path, dpi=150, bbox_inches="tight")
    plt.close(fig)
    print(f"[plots] Сохранено: {path}")


def plot_metrics_bars(results: list[dict[str, Any]], results_dir: str) -> None:
    metric_keys = ["precision", "recall", "f1", "roc_auc"]
    metric_labels = ["Precision", "Recall", "F1", "ROC-AUC"]
    models = [r["model_name"] for r in results]
    x = np.arange(len(models))
    width = 0.18

    fig, ax = plt.subplots(figsize=(9, 5))
    for i, (key, label) in enumerate(zip(metric_keys, metric_labels)):
        vals = [r.get(key, 0) or 0 for r in results]
        bars = ax.bar(x + i * width, vals, width, label=label, color=COLORS[i % len(COLORS)])
        for bar, v in zip(bars, vals):
            ax.text(bar.get_x() + bar.get_width() / 2, bar.get_height() + 0.01,
                    f"{v:.2f}", ha="center", va="bottom", fontsize=8)

    ax.set_xticks(x + width * (len(metric_keys) - 1) / 2)
    ax.set_xticklabels(models, fontsize=10)
    ax.set_ylim(0, 1.12)
    ax.set_ylabel("Значение метрики")
    ax.set_title("Сравнение метрик качества антифрод-моделей")
    ax.legend()
    ax.grid(axis="y", alpha=0.3)
    fig.tight_layout()
    path = _out(results_dir, "metrics_bars.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    print(f"[plots] Сохранено: {path}")


def plot_latency(results: list[dict[str, Any]], results_dir: str) -> None:
    """Столбцы p50/p95/p99 только для supervised моделей (у Spark N/A)."""
    supervised = [r for r in results if r.get("latency_p95_ms") is not None]
    if not supervised:
        print("[plots] Нет данных latency — пропуск.")
        return

    labels = [r["model_name"] for r in supervised]
    p50 = [r.get("latency_p50_ms", 0) for r in supervised]
    p95 = [r.get("latency_p95_ms", 0) for r in supervised]
    p99 = [r.get("latency_p99_ms", 0) for r in supervised]

    x = np.arange(len(labels))
    width = 0.25
    fig, ax = plt.subplots(figsize=(7, 5))
    ax.bar(x - width, p50, width, label="p50", color="#64B5F6")
    ax.bar(x,         p95, width, label="p95", color="#1565C0")
    ax.bar(x + width, p99, width, label="p99", color="#0D47A1")
    ax.set_xticks(x); ax.set_xticklabels(labels)
    ax.set_ylabel("Latency (мс)")
    ax.set_title("Latency единичного предсказания (real-time режим)")
    ax.legend()
    ax.grid(axis="y", alpha=0.3)
    fig.tight_layout()
    path = _out(results_dir, "latency_distribution.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    print(f"[plots] Сохранено: {path}")


def plot_throughput(results: list[dict[str, Any]], results_dir: str) -> None:
    fig, ax = plt.subplots(figsize=(8, 5))
    for i, r in enumerate(results):
        tps_vals = []
        bs_vals = []
        for bs in BATCH_SIZES:
            k = f"tps_batch_{bs}"
            if k in r and r[k] is not None:
                bs_vals.append(bs)
                tps_vals.append(r[k])
        if bs_vals:
            ax.plot(bs_vals, tps_vals, marker="o", label=r["model_name"],
                    color=COLORS[i % len(COLORS)], lw=2)

    ax.set_xscale("log")
    ax.set_yscale("log")
    ax.set_xlabel("Размер батча")
    ax.set_ylabel("Throughput (предсказаний/сек)")
    ax.set_title("Throughput: ML vs Spark по размеру батча")
    ax.legend()
    ax.grid(True, which="both", alpha=0.3)
    fig.tight_layout()
    path = _out(results_dir, "throughput_vs_batch.png")
    fig.savefig(path, dpi=150)
    plt.close(fig)
    print(f"[plots] Сохранено: {path}")


def generate_all(results: list[dict[str, Any]], y_test: np.ndarray, results_dir: str) -> None:
    plot_roc_curves(results, y_test, results_dir)
    plot_confusion_matrices(results, results_dir)
    plot_metrics_bars(results, results_dir)
    plot_latency(results, results_dir)
    plot_throughput(results, results_dir)
