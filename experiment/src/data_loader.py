"""
Загрузка датасета для сравнительного эксперимента.

Режим 1 (по умолчанию): синтетика N строк с ~5% фрода, формат как creditcard.csv.
Режим 2: реальный Kaggle Credit Card Fraud (переменная EXPERIMENT_DATA_PATH или аргумент).
"""
from __future__ import annotations

import os

import numpy as np
import pandas as pd
from sklearn.model_selection import train_test_split

FEATURE_COLS = [f"V{i}" for i in range(1, 29)] + ["Amount", "Time"]
LABEL_COL = "Class"
RANDOM_STATE = 42


def generate_synthetic(n: int = 100_000, fraud_ratio: float = 0.05) -> pd.DataFrame:
    """Воспроизводимый синтетический датасет формата creditcard.csv."""
    rng = np.random.default_rng(RANDOM_STATE)
    n_fraud = int(n * fraud_ratio)
    n_legit = n - n_fraud

    X_legit = rng.normal(0, 1, (n_legit, 28))
    amount_legit = rng.lognormal(3, 1.5, n_legit)
    time_legit = rng.uniform(0, 172800, n_legit)

    X_fraud = rng.normal(0, 1, (n_fraud, 28))
    for j in range(28):
        X_fraud[:, j] += rng.normal(1.5, 0.5, n_fraud)
    amount_fraud = rng.lognormal(3, 1.5, n_fraud) * rng.uniform(5, 20, n_fraud)
    time_fraud = rng.uniform(0, 172800, n_fraud)

    X = np.vstack([X_legit, X_fraud])
    amounts = np.concatenate([amount_legit, amount_fraud])
    times = np.concatenate([time_legit, time_fraud])
    y = np.array([0] * n_legit + [1] * n_fraud)

    df = pd.DataFrame(X, columns=[f"V{i}" for i in range(1, 29)])
    df["Amount"] = amounts
    df["Time"] = times
    df[LABEL_COL] = y

    # перемешать
    df = df.sample(frac=1, random_state=RANDOM_STATE).reset_index(drop=True)
    return df


def load_kaggle(path: str) -> pd.DataFrame:
    """Загружает реальный creditcard.csv с Kaggle."""
    df = pd.read_csv(path)
    required = set(FEATURE_COLS + [LABEL_COL])
    missing = required - set(df.columns)
    if missing:
        raise ValueError(f"Датасет не содержит столбцов: {missing}")
    return df[FEATURE_COLS + [LABEL_COL]]


def load_dataset(path: str | None = None, n_synth: int = 100_000) -> pd.DataFrame:
    """
    Единая точка загрузки.
    path=None или файл не существует → синтетика n_synth строк.
    path задан и файл существует → Kaggle creditcard.csv.
    """
    env_path = os.environ.get("EXPERIMENT_DATA_PATH", path)
    if env_path and os.path.isfile(env_path):
        print(f"[data_loader] Загружаем реальный датасет: {env_path}")
        df = load_kaggle(env_path)
        print(f"[data_loader] Строк: {len(df)}, фрод: {df[LABEL_COL].sum()} ({df[LABEL_COL].mean()*100:.2f}%)")
        return df
    print(f"[data_loader] Генерируем синтетику {n_synth} строк (random_state={RANDOM_STATE})")
    df = generate_synthetic(n_synth)
    print(f"[data_loader] Строк: {len(df)}, фрод: {df[LABEL_COL].sum()} ({df[LABEL_COL].mean()*100:.2f}%)")
    return df


def split(df: pd.DataFrame, test_size: float = 0.2):
    """Стратифицированный split, такой же как в antifraud-ml/train.py."""
    X = df[FEATURE_COLS].values.astype(np.float64)
    y = df[LABEL_COL].values.astype(np.int32)
    return train_test_split(X, y, test_size=test_size, random_state=RANDOM_STATE, stratify=y)
