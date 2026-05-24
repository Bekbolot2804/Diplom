# Датасеты

Рекомендуемый публичный набор: [Credit Card Fraud Detection (Kaggle)](https://www.kaggle.com/datasets/mlg-ulb/creditcardfraud).

1. Скачайте `creditcard.csv`.
2. При запуске ML-контейнера смонтируйте файл и задайте переменную:

```bash
docker compose run --rm -v /path/to/creditcard.csv:/data/creditcard.csv \
  -e TRAIN_DATA_PATH=/data/creditcard.csv \
  antifraud-ml python /app/train.py
```

Либо положите CSV в том `ml_models` и перезапустите сервис с `TRAIN_DATA_PATH`.

Колонки должны включать `V1`…`V28`, `Time`, `Amount`, `Class` (как в оригинале).
