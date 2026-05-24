"""
Утилиты сохранения и форматирования метрик сравнительного эксперимента.
"""
from __future__ import annotations

import csv
import json
import os
from typing import Any

SUMMARY_KEYS = [
    "model_name",
    "model_type",
    "train_time_s",
    "precision",
    "recall",
    "f1",
    "roc_auc",
    "pr_auc",
    "latency_mean_ms",
    "latency_p50_ms",
    "latency_p95_ms",
    "latency_p99_ms",
    "tps_batch_1",
    "tps_batch_100",
    "tps_batch_1000",
    "tps_batch_10000",
    "tps_batch_100000",
]


def save_json(results: list[dict[str, Any]], path: str) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    # убираем непереносимые типы (numpy arrays → list уже сделано в пайплайне)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(results, f, ensure_ascii=False, indent=2, default=str)
    print(f"[metrics] JSON сохранён: {path}")


def save_csv(results: list[dict[str, Any]], path: str) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    fieldnames = [k for k in SUMMARY_KEYS if any(k in r for r in results)]
    with open(path, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames, extrasaction="ignore")
        writer.writeheader()
        for r in results:
            writer.writerow({k: r.get(k, "") for k in fieldnames})
    print(f"[metrics] CSV сохранён: {path}")


def print_summary_table(results: list[dict[str, Any]]) -> None:
    """Выводит сравнительную таблицу в stdout."""
    header = f"{'Модель':<20} {'F1':>6} {'ROC-AUC':>8} {'Precision':>10} {'Recall':>8} {'Train(s)':>10} {'lat_p95(ms)':>12}"
    print("\n" + "=" * len(header))
    print("РЕЗУЛЬТАТЫ ЭКСПЕРИМЕНТА")
    print("=" * len(header))
    print(header)
    print("-" * len(header))
    for r in results:
        lat = r.get("latency_p95_ms")
        lat_str = f"{lat:.2f}" if lat is not None else "N/A (batch)"
        print(
            f"{r.get('model_name','?'):<20} "
            f"{r.get('f1',0):>6.4f} "
            f"{r.get('roc_auc',0):>8.4f} "
            f"{r.get('precision',0):>10.4f} "
            f"{r.get('recall',0):>8.4f} "
            f"{r.get('train_time_s',0):>10.1f} "
            f"{lat_str:>12}"
        )
    print("=" * len(header))
    print()
    # Throughput батчей
    print("Throughput (предсказаний/сек) по размеру батча:")
    print(f"{'Модель':<20} {'B=100':>8} {'B=1000':>8} {'B=10k':>8} {'B=100k':>8}")
    print("-" * 60)
    for r in results:
        def _tps(b):
            v = r.get(f"tps_batch_{b}")
            return f"{v:>8}" if v else "    N/A"
        print(f"{r.get('model_name','?'):<20} {_tps(100)} {_tps(1000)} {_tps(10000)} {_tps(100000)}")
    print()
