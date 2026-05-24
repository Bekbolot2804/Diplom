#!/bin/sh
set -e
if [ ! -f "${MODEL_DIR:-/models}/model.joblib" ]; then
  echo "Training model..."
  python /app/train.py
fi
exec uvicorn app:app --host 0.0.0.0 --port 8000
