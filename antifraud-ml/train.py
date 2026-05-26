#!/usr/bin/env python3
"""Обучение ML-моделей (LR, RF, XGBoost, MLP) на синтетических или CSV данных (формат как creditcard)."""
import os
import sys

import joblib
import numpy as np
import pandas as pd
from sklearn.linear_model import LogisticRegression
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import classification_report, f1_score
from sklearn.model_selection import train_test_split
from sklearn.neural_network import MLPClassifier
from xgboost import XGBClassifier


def load_or_generate(path: str | None) -> pd.DataFrame:
    if path and os.path.isfile(path):
        df = pd.read_csv(path)
        return df
    rng = np.random.default_rng(42)
    n = 20000
    X = rng.normal(size=(n, 28))
    # имитация мошенничества: сдвиг и большая сумма
    fraud_idx = rng.choice(n, size=int(n * 0.05), replace=False)
    amount = rng.lognormal(3, 1.5, n)
    amount[fraud_idx] *= rng.uniform(5, 20, size=len(fraud_idx))
    for i in fraud_idx:
        X[i] += rng.normal(2, 0.5, 28)
    time_col = rng.uniform(0, 172800, n)
    y = np.zeros(n, dtype=int)
    y[fraud_idx] = 1
    df = pd.DataFrame(X, columns=[f"V{i+1}" for i in range(28)])
    df["Amount"] = amount
    df["Time"] = time_col
    df["Class"] = y
    return df


def main():
    out_dir = os.environ.get("MODEL_DIR", "/models")
    os.makedirs(out_dir, exist_ok=True)
    data_path = os.environ.get("TRAIN_DATA_PATH")
    df = load_or_generate(data_path)
    feature_cols = [c for c in df.columns if c not in ("Class", "Time")]
    if "Time" in df.columns:
        feature_cols.append("Time")
    X = df[feature_cols].values.astype(np.float64)
    y = df["Class"].values.astype(np.int32)
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.2, random_state=42, stratify=y
    )
    models = {
        "logistic_regression": LogisticRegression(
            max_iter=1000,
            class_weight="balanced",
            random_state=42,
        ),
        "random_forest": RandomForestClassifier(
            n_estimators=120, max_depth=12, class_weight="balanced", random_state=42, n_jobs=-1
        ),
        "xgboost": XGBClassifier(
            n_estimators=200,
            max_depth=6,
            learning_rate=0.05,
            subsample=0.9,
            random_state=42,
            eval_metric="logloss",
        ),
        "mlp": MLPClassifier(
            hidden_layer_sizes=(48, 24),
            max_iter=40,
            random_state=42,
            early_stopping=True,
            validation_fraction=0.15,
        ),
    }
    best_name, best_f1 = None, -1.0
    best_model = None
    for name, clf in models.items():
        clf.fit(X_train, y_train)
        pred = clf.predict(X_test)
        f1 = f1_score(y_test, pred, zero_division=0)
        print(name, classification_report(y_test, pred, zero_division=0))
        if f1 > best_f1:
            best_f1, best_name, best_model = f1, name, clf
    assert best_model is not None
    artifact = {
        "model": best_model,
        "feature_cols": feature_cols,
        "name": best_name,
    }
    joblib.dump(artifact, os.path.join(out_dir, "model.joblib"))
    print("Saved best:", best_name, "F1=", best_f1, "->", out_dir)


if __name__ == "__main__":
    main()
