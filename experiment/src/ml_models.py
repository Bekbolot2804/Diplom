"""
ML-пайплайн для сравнительного эксперимента.

Обучает LogisticRegression, RandomForest, XGBoost, MLP на тренировочном сплите,
оценивает качество и производительность (latency / throughput)
на тестовом сплите с теми же гиперпараметрами, что и в production
(antifraud-ml/train.py), чтобы результаты были сопоставимы.
"""
from __future__ import annotations

import time
from typing import Any

import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
    average_precision_score,
)
from sklearn.neural_network import MLPClassifier
from xgboost import XGBClassifier

BATCH_SIZES = [1, 100, 1_000, 10_000]
LATENCY_SINGLE_REPEATS = 500   # сколько раз измеряем единичный предикт


def _model_configs() -> dict[str, Any]:
    """Гиперпараметры идентичны antifraud-ml/train.py."""
    return {
        "LogisticRegression": LogisticRegression(
            max_iter=1000,
            class_weight="balanced",
            random_state=42,
        ),
        "RandomForest": RandomForestClassifier(
            n_estimators=120,
            max_depth=12,
            class_weight="balanced",
            random_state=42,
            n_jobs=-1,
        ),
        "XGBoost": XGBClassifier(
            n_estimators=200,
            max_depth=6,
            learning_rate=0.05,
            subsample=0.9,
            random_state=42,
            eval_metric="logloss",
            verbosity=0,
        ),
        "MLP": MLPClassifier(
            hidden_layer_sizes=(48, 24),
            max_iter=40,
            random_state=42,
            early_stopping=True,
            validation_fraction=0.15,
        ),
    }


def _latency_single(model, X_test: np.ndarray) -> dict[str, float]:
    """Замер latency единичного предикта (worst-case real-time гейт)."""
    sample = X_test[:1]
    times_ns = []
    for _ in range(LATENCY_SINGLE_REPEATS):
        t0 = time.perf_counter_ns()
        model.predict_proba(sample)
        times_ns.append(time.perf_counter_ns() - t0)
    times_ms = [t / 1e6 for t in times_ns]
    return {
        "latency_mean_ms": float(np.mean(times_ms)),
        "latency_p50_ms": float(np.percentile(times_ms, 50)),
        "latency_p95_ms": float(np.percentile(times_ms, 95)),
        "latency_p99_ms": float(np.percentile(times_ms, 99)),
    }


def _throughput(model, X_test: np.ndarray) -> dict[str, float]:
    """TPS (предсказаний/с) для разных размеров батча."""
    result: dict[str, float] = {}
    for bs in BATCH_SIZES:
        batch = X_test[:bs]
        t0 = time.perf_counter()
        model.predict_proba(batch)
        elapsed = time.perf_counter() - t0
        result[f"tps_batch_{bs}"] = round(bs / max(elapsed, 1e-9))
    return result


def train_and_eval(
    X_train: np.ndarray,
    X_test: np.ndarray,
    y_train: np.ndarray,
    y_test: np.ndarray,
) -> list[dict[str, Any]]:
    """
    Обучает три модели и возвращает список словарей с результатами.
    Каждый словарь: model_name, train_time_s, качество, latency, throughput.
    """
    results = []
    for name, clf in _model_configs().items():
        print(f"[ml_models] Обучение {name}...")
        t0 = time.perf_counter()
        clf.fit(X_train, y_train)
        train_time = time.perf_counter() - t0
        print(f"[ml_models] {name} обучен за {train_time:.1f}с")

        y_pred = clf.predict(X_test)
        y_proba = clf.predict_proba(X_test)[:, 1]

        rec = {
            "model_name": name,
            "model_type": "supervised_classification",
            "train_time_s": round(train_time, 3),
            "precision": round(precision_score(y_test, y_pred, zero_division=0), 4),
            "recall": round(recall_score(y_test, y_pred, zero_division=0), 4),
            "f1": round(f1_score(y_test, y_pred, zero_division=0), 4),
            "roc_auc": round(roc_auc_score(y_test, y_proba), 4),
            "pr_auc": round(average_precision_score(y_test, y_proba), 4),
            "confusion_matrix": confusion_matrix(y_test, y_pred).tolist(),
            "y_proba": y_proba.tolist(),
        }
        rec.update(_latency_single(clf, X_test))
        rec.update(_throughput(clf, X_test))

        print(classification_report(y_test, y_pred, zero_division=0))
        results.append(rec)

    return results
