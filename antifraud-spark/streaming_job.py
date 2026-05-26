#!/usr/bin/env python3
"""
Микробатчевая обработка необработанных транзакций через Spark MLlib KMeans.
Результаты пишутся в PostgreSQL (spark_fraud_score, spark_is_fraud, spark_processed).

Исправление критической проблемы: ранее использовался sklearn KMeans на driver
с df.collect(), что приводило к OOM при больших объёмах. Теперь кластеризация
выполняется полностью в Spark через pyspark.ml.clustering.KMeans (MLlib).
"""
from __future__ import annotations

import json
import os
import re
import time

import psycopg2
from pyspark.sql import SparkSession, functions as F
from pyspark.ml.clustering import KMeans
from pyspark.ml.feature import VectorAssembler
from pyspark.sql.types import FloatType, BooleanType

BATCH_SECONDS = int(os.environ.get("BATCH_SECONDS", "5"))
JDBC_URL = os.environ["JDBC_URL"]
JDBC_USER = os.environ["JDBC_USER"]
JDBC_PASSWORD = os.environ["JDBC_PASSWORD"]
SPARK_FREEZE_SCORE_THRESHOLD = float(os.environ.get("SPARK_FREEZE_SCORE_THRESHOLD", "0.9"))
SPARK_FREEZE_ENABLED = os.environ.get("SPARK_FREEZE_ENABLED", "true").lower() in ("1", "true", "yes")


def parse_jdbc(url: str) -> tuple[str, str, str]:
    m = re.match(r"jdbc:postgresql://([^:/]+)(?::(\d+))?/(\w+)", url)
    if not m:
        raise ValueError("JDBC_URL must be jdbc:postgresql://host[:port]/db")
    host, port, db = m.group(1), m.group(2) or "5432", m.group(3)
    return host, port, db


def pg_connect():
    host, port, db = parse_jdbc(JDBC_URL)
    return psycopg2.connect(host=host, port=port, dbname=db,
                            user=JDBC_USER, password=JDBC_PASSWORD)


def extract_v28(features_json: str | None) -> float:
    """Извлекает 29-й признак (индекс 28) из JSON-массива."""
    if not features_json:
        return 0.0
    try:
        arr = json.loads(features_json)
        return float(arr[28]) if len(arr) > 28 else 0.0
    except Exception:
        return 0.0


def process_batch(spark: SparkSession) -> int:
    """Читает незаписанные транзакции, кластеризует MLlib KMeans, пишет результаты."""
    subquery = (
        "(SELECT id, amount, features_json FROM transactions "
        "WHERE spark_processed = false ORDER BY id LIMIT 5000) t"
    )
    df = (
        spark.read.format("jdbc")
        .option("url", JDBC_URL)
        .option("driver", "org.postgresql.Driver")
        .option("dbtable", subquery)
        .option("user", JDBC_USER)
        .option("password", JDBC_PASSWORD)
        .load()
    )

    count = df.count()
    if count == 0:
        return 0

    # UDF для извлечения признака V28 из JSON
    extract_udf = F.udf(extract_v28, FloatType())
    df = df.withColumn("v28", extract_udf(F.col("features_json"))) \
           .withColumn("amount_f", F.col("amount").cast(FloatType()))

    assembler = VectorAssembler(inputCols=["amount_f", "v28"], outputCol="features")
    feature_df = assembler.transform(df).select("id", "amount_f", "v28", "features")

    if count < 4:
        # Эвристика для малых батчей: используем amount как прокси фрод-скора
        scored = feature_df.withColumn(
            "spark_fraud_score",
            F.least(F.lit(1.0), F.abs(F.col("amount_f")) / F.lit(10000.0))
        ).withColumn(
            "spark_is_fraud",
            F.col("spark_fraud_score") > F.lit(0.85)
        )
    else:
        # Spark MLlib KMeans — кластеризация на воркерах (не на driver)
        n_clusters = min(3, count)
        kmeans = KMeans(k=int(n_clusters), seed=42, maxIter=20, featuresCol="features", predictionCol="cluster")
        model = kmeans.fit(feature_df)
        predicted = model.transform(feature_df)

        # Размеры кластеров
        cluster_sizes = predicted.groupBy("cluster").count().collect()
        sizes_dict = {row["cluster"]: row["count"] for row in cluster_sizes}
        rare_cluster = min(sizes_dict, key=lambda c: sizes_dict[c])

        # Евклидово расстояние до центроида кластера (через Spark, без collect)
        centers = model.clusterCenters()
        centers_broadcast = spark.sparkContext.broadcast(centers)

        @F.udf(FloatType())
        def dist_to_center(cluster_id: int, amount_f: float, v28: float) -> float:
            import math
            c = centers_broadcast.value[int(cluster_id)]
            return float(math.sqrt((amount_f - c[0]) ** 2 + (v28 - c[1]) ** 2))

        @F.udf(BooleanType())
        def is_rare_cluster(cluster_id: int) -> bool:
            return int(cluster_id) == rare_cluster

        with_dist = predicted.withColumn(
            "dist",
            dist_to_center(F.col("cluster"), F.col("amount_f"), F.col("v28"))
        )

        # 90-й перцентиль расстояния (approxQuantile — работает на всём датасете)
        threshold = with_dist.approxQuantile("dist", [0.9], 0.01)[0]

        @F.udf(FloatType())
        def fraud_score(dist: float) -> float:
            return float(min(1.0, dist / (threshold + 1e-6)))

        @F.udf(BooleanType())
        def fraud_flag(cluster_id: int, dist: float) -> bool:
            return int(cluster_id) == rare_cluster and dist > threshold * 0.5

        scored = with_dist.withColumn(
            "spark_fraud_score", fraud_score(F.col("dist"))
        ).withColumn(
            "spark_is_fraud", fraud_flag(F.col("cluster"), F.col("dist"))
        )

    results = scored.select("id", "spark_fraud_score", "spark_is_fraud").collect()

    conn = pg_connect()
    try:
        with conn.cursor() as cur:
            for row in results:
                tx_id = int(row["id"])
                score = float(row["spark_fraud_score"])
                is_fraud = bool(row["spark_is_fraud"])
                cur.execute(
                    """
                    UPDATE transactions
                    SET spark_fraud_score = %s,
                        spark_is_fraud = %s,
                        spark_processed = true
                    WHERE id = %s
                    """,
                    (score, is_fraud, tx_id),
                )
                if (
                    SPARK_FREEZE_ENABLED
                    and is_fraud
                    and score >= SPARK_FREEZE_SCORE_THRESHOLD
                ):
                    cur.execute(
                        """
                        UPDATE users u
                        SET fraud_frozen = true,
                            fraud_frozen_at = NOW(),
                            fraud_frozen_reason = %s,
                            fraud_frozen_tx_id = %s
                        FROM accounts a
                        WHERE a.user_id = u.id
                          AND a.id = (SELECT account_id FROM transactions WHERE id = %s)
                          AND u.fraud_frozen = false
                        """,
                        (
                            f"SPARK_SCORE>={SPARK_FREEZE_SCORE_THRESHOLD}",
                            tx_id,
                            tx_id,
                        ),
                    )
        conn.commit()
    finally:
        conn.close()

    return len(results)


def main():
    spark = (
        SparkSession.builder
        .appName("antifraud-mllib-streaming")
        .getOrCreate()
    )
    spark.sparkContext.setLogLevel("WARN")

    try:
        while True:
            processed = process_batch(spark)
            if processed == 0:
                time.sleep(BATCH_SECONDS)
            else:
                print(f"[antifraud-spark] Обработано транзакций: {processed}")
    finally:
        spark.stop()


if __name__ == "__main__":
    main()
