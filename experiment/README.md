# Сравнительный эксперимент ML vs Spark KMeans

Офлайн-исследование для дипломной работы: сравнение методов обучения с учителем (RandomForest, XGBoost, MLP) и без учителя (Apache Spark MLlib KMeans) на задаче обнаружения мошеннических транзакций.

---

## Что делает эксперимент

1. Загружает датасет (синтетика 100k или Kaggle Credit Card Fraud).
2. Обучает 3 ML-модели (RF, XGB, MLP) с замером latency и throughput.
3. Обучает Spark MLlib KMeans на 30 признаках без разметки.
4. Вычисляет метрики качества (Precision, Recall, F1, ROC-AUC) и ресурсов.
5. Генерирует 5 графиков PNG и два отчётных файла (CSV + JSON).
6. Выводит черновик вывода для пояснительной записки.

**Этот модуль никак не влияет на production-сервисы** (`backend/`, `antifraud-ml/`, `antifraud-spark/`, `frontend/`).

---

## Требования

- Python 3.11+
- Java 17 (нужен PySpark): `java -version`
- Docker (опционально, для изолированного запуска)

---

## Запуск локально

```bash
cd /home/user2204/Diplom/experiment

# 1. Установить зависимости
pip install -r requirements.txt

# 2. Запустить (синтетика 100k, ~5–15 мин)
python src/run_experiment.py

# 3. Результаты
ls results/
# comparison.json, comparison.csv, *.png
```

### С реальным датасетом Kaggle

1. Скачайте `creditcard.csv` с [Kaggle Credit Card Fraud Detection](https://www.kaggle.com/datasets/mlg-ulb/creditcardfraud) (через сайт или `kaggle datasets download mlg-ulb/creditcardfraud`).
2. Положите файл в `experiment/data/creditcard.csv`.
3. Запустите:

```bash
EXPERIMENT_DATA_PATH=data/creditcard.csv python src/run_experiment.py
```

Время: ~15–40 мин на 285k строк.

---

## Запуск через Docker

```bash
# Из корня репозитория:
docker build -t diplom-experiment ./experiment

# Синтетика
docker run --rm -v "$(pwd)/experiment/results:/app/results" diplom-experiment

# Реальный датасет (если лежит в experiment/data/):
docker run --rm \
  -v "$(pwd)/experiment/results:/app/results" \
  -v "$(pwd)/experiment/data:/app/data" \
  -e EXPERIMENT_DATA_PATH=/app/data/creditcard.csv \
  diplom-experiment
```

---

## Выходные файлы

| Файл | Описание |
|------|----------|
| `results/comparison.csv` | Сводная таблица метрик всех моделей |
| `results/comparison.json` | Полные результаты включая confusion matrix |
| `results/roc_curves.png` | ROC-кривые на одном графике |
| `results/confusion_matrices.png` | Матрицы ошибок по моделям |
| `results/metrics_bars.png` | Столбцы F1/Precision/Recall/ROC-AUC |
| `results/latency_distribution.png` | p50/p95/p99 latency (только ML) |
| `results/throughput_vs_batch.png` | TPS: ML vs Spark по размеру батча |

---

## Структура модуля

```
experiment/
  src/
    data_loader.py      — загрузка/генерация датасета
    ml_models.py        — RF, XGB, MLP с замером производительности
    spark_kmeans.py     — Spark MLlib KMeans (local[*])
    metrics.py          — сохранение CSV/JSON, таблица в stdout
    resource_monitor.py — CPU/RAM трекер через psutil
    plots.py            — генерация PNG-графиков
    run_experiment.py   — главный пайплайн
  data/                 — сюда кладётся creditcard.csv
  results/              — сюда сохраняются PNG/CSV/JSON
  requirements.txt
  Dockerfile
```

---

## Связь с архитектурой проекта

Результаты эксперимента обосновывают архитектурное решение платёжного шлюза:

- **ML (supervised)** показывает высокое F1 и latency < 10 мс → используется как **синхронный гейт** в `antifraud-ml/`.
- **Spark KMeans (unsupervised)** масштабируется на батчах, но не достигает F1 supervised-моделей без разметки → используется как **асинхронный ретроспективный анализ** в `antifraud-spark/`.
