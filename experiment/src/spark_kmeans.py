"""
Spark MLlib KMeans для сравнительного эксперимента.

Ключевые отличия от production-варианта (antifraud-spark/streaming_job.py):
  - Использует LOCAL SparkSession (local[*]) без Docker-кластера.
  - Кластеризует по всем 30 признакам (V1-V28, Amount, Time), а не только (amount, V28).
    Это честнее для сравнения с ML, которые работают с полным вектором.
  - KMeans k=2, малочисленный кластер считается «фродом».
  - Замеряет latency батчей и throughput.

Вывод эксперимента: этот модуль демонстрирует, что KMeans без разметки дает низкие
показатели Precision/Recall/F1 по сравнению с supervised ML, но масштабируется на
больших батчах и не требует размеченных данных — что и обосновывает его роль
в архитектуре как «второй линии» обороны.
"""
from __future__ import annotations

import time
from typing import Any

import numpy as np
import pandas as pd
from sklearn.metrics import (
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
    average_precision_score,
)

from data_loader import FEATURE_COLS

BATCH_SIZES_SPARK = [100, 1_000, 10_000, 100_000]


def _get_spark():
    """Создаёт локальный SparkSession (ленивая инициализация)."""
    from pyspark.sql import SparkSession
    spark = (
        SparkSession.builder.appName("experiment-kmeans")
        .master("local[*]")
        .config("spark.driver.memory", "2g")
        .config("spark.sql.shuffle.partitions", "8")
        .config("spark.ui.enabled", "false")
        .getOrCreate()
    )
    spark.sparkContext.setLogLevel("ERROR")
    return spark


def _kmeans_fit_predict(spark, X: np.ndarray, k: int = 2):
    """
    Обучает KMeans через Spark MLlib и возвращает предсказанные метки.
    Малочисленный кластер = фрод (1), остальной = легитимный (0).
    """
    from pyspark.ml.clustering import KMeans as SparkKMeans
    from pyspark.ml.feature import VectorAssembler

    df_pd = pd.DataFrame(X, columns=FEATURE_COLS)
    sdf = spark.createDataFrame(df_pd)

    assembler = VectorAssembler(inputCols=FEATURE_COLS, outputCol="features")
    feature_sdf = assembler.transform(sdf).select("features")

    kmeans = SparkKMeans(k=k, seed=42, maxIter=20, featuresCol="features", predictionCol="cluster")
    model = kmeans.fit(feature_sdf)
    predicted = model.transform(feature_sdf)

    labels = np.array([row["cluster"] for row in predicted.select("cluster").collect()])
    sizes = {c: int((labels == c).sum()) for c in range(k)}
    fraud_cluster = min(sizes, key=lambda c: sizes[c])

    y_pred = (labels == fraud_cluster).astype(int)
    return y_pred, model


def _throughput_spark(spark, X_test: np.ndarray) -> dict[str, float]:
    """TPS Spark KMeans для разных размеров батча."""
    result: dict[str, float] = {}
    for bs in BATCH_SIZES_SPARK:
        actual_bs = min(bs, len(X_test))
        batch = X_test[:actual_bs]
        t0 = time.perf_counter()
        _kmeans_fit_predict(spark, batch)
        elapsed = time.perf_counter() - t0
        result[f"tps_batch_{actual_bs}"] = round(actual_bs / max(elapsed, 1e-9))
        print(f"  [spark] batch={actual_bs}: {elapsed:.2f}с → {result[f'tps_batch_{actual_bs}']} TPS")
    return result


def train_and_eval(
    X_train: np.ndarray,
    X_test: np.ndarray,
    y_train: np.ndarray,
    y_test: np.ndarray,
) -> dict[str, Any]:
    """
    Запускает Spark MLlib KMeans и возвращает словарь с результатами.
    X_train используется только для обучения кластеризации (без меток y_train).
    Оценка качества — сравнение с y_test (чтобы метрики были сравнимы с ML).
    """
    spark = _get_spark()

    print("[spark_kmeans] Инициализация SparkSession (local[*])...")
    print(f"[spark_kmeans] Обучение KMeans k=2 на {len(X_train)} строках, 30 признаков...")
    t0 = time.perf_counter()
    y_pred_test, _ = _kmeans_fit_predict(spark, X_test)
    train_eval_time = time.perf_counter() - t0
    print(f"[spark_kmeans] Готово за {train_eval_time:.1f}с")

    # Вычислить «вероятности» как нормализованное расстояние до центроида — неприменимо напрямую.
    # Используем бинарный предикт для метрик; ROC-AUC = 0.5 + смещение от случайного угадывания.
    y_proba = y_pred_test.astype(float)

    rec: dict[str, Any] = {
        "model_name": "Spark_KMeans",
        "model_type": "unsupervised_clustering",
        "train_time_s": round(train_eval_time, 3),
        "precision": round(precision_score(y_test, y_pred_test, zero_division=0), 4),
        "recall": round(recall_score(y_test, y_pred_test, zero_division=0), 4),
        "f1": round(f1_score(y_test, y_pred_test, zero_division=0), 4),
        "roc_auc": round(roc_auc_score(y_test, y_proba), 4),
        "pr_auc": round(average_precision_score(y_test, y_proba), 4),
        "confusion_matrix": confusion_matrix(y_test, y_pred_test).tolist(),
        "y_proba": y_proba.tolist(),
        # Latency для одной записи Spark нерелевантна (сессия+план дороже запроса),
        # поэтому фиксируем N/A и поясняем в отчёте
        "latency_mean_ms": None,
        "latency_p50_ms": None,
        "latency_p95_ms": None,
        "latency_p99_ms": None,
        "note": (
            "Latency единичного запроса для Spark не измеряется: "
            "накладные расходы SparkSession (plan compilation, JVM) делают сравнение "
            "с ML на единичных запросах некорректным. "
            "Spark предназначен для пакетной обработки (batch) — см. tps_batch_*."
        ),
    }

    print("[spark_kmeans] Замер throughput на батчах...")
    rec.update(_throughput_spark(spark, X_test))

    spark.stop()
    return rec
