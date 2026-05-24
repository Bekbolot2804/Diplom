import os
import time

import joblib
import numpy as np
from fastapi import FastAPI
from pydantic import BaseModel, Field

MODEL_PATH = os.path.join(os.environ.get("MODEL_DIR", "/models"), "model.joblib")

app = FastAPI(title="Antifraud ML", version="1.0.0")
_artifact = None
_load_error: str | None = None


def load_model():
    global _artifact, _load_error
    if _artifact is not None:
        return
    if not os.path.isfile(MODEL_PATH):
        _load_error = "model_missing"
        return
    try:
        _artifact = joblib.load(MODEL_PATH)
        _load_error = None
    except Exception as e:
        _load_error = str(e)


class PredictRequest(BaseModel):
    features: list[float] = Field(..., min_length=30, max_length=30)


class PredictResponse(BaseModel):
    fraud_probability: float
    is_fraud: bool
    model: str


@app.on_event("startup")
def startup():
    load_model()


@app.get("/health")
def health():
    load_model()
    ok = _artifact is not None
    return {"status": "ok" if ok else "degraded", "model_loaded": ok, "error": _load_error}


@app.post("/predict", response_model=PredictResponse)
def predict(req: PredictRequest):
    load_model()
    if _artifact is None:
        return PredictResponse(fraud_probability=0.0, is_fraud=False, model="none")
    model = _artifact["model"]
    name = _artifact.get("name", "unknown")
    x = np.array(req.features, dtype=np.float64).reshape(1, -1)
    if hasattr(model, "predict_proba"):
        proba = float(model.predict_proba(x)[0, 1])
    else:
        proba = float(model.predict(x)[0])
    is_fraud = proba >= 0.5
    return PredictResponse(fraud_probability=proba, is_fraud=is_fraud, model=name)
