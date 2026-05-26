# Перенос на ноутбук и демонстрация антифрода

Пошаговая инструкция для показа работающих **Frontend**, **Backend**, **ML-антифрода** и **Spark Big Data-антифрода**.

---

## 1. Перенос с ПК на ноутбук

### Вариант A — Git (предпочтительно)

**На ПК** (если репозиторий ещё не на GitHub/GitLab):

```bash
cd /path/to/Diplom
git init
git add .
git commit -m "Diplom: payment gateway snapshot"
git remote add origin <URL>
git push -u origin main
```

**На ноутбуке:**

```bash
git clone <URL> Diplom
cd Diplom
docker compose build
docker compose up -d
```

Не коммитить: `.env`, `node_modules/`, `backend/target/`, Docker volumes, приватные ключи TLS, большие CSV.

### Вариант B — архив (USB / облако)

**На ПК:**

```bash
cd /path/to/Diplom
chmod +x scripts/pack-for-transfer.sh
./scripts/pack-for-transfer.sh
```

Появится файл `diplom-project.tar.gz` в корне проекта. Скопируйте его на ноутбук.

**На ноутбуке:**

```bash
tar -xzvf diplom-project.tar.gz
cd Diplom
docker compose build
docker compose up -d
```

Готовые Docker volumes с ПК переносить не нужно: БД и ML-модель создаются заново при первом запуске (обучение ML — 1–3 мин).

### Порты на ноутбуке

| Порт | Сервис |
|------|--------|
| 3000 | Frontend |
| 8088 | Backend (по умолчанию; см. `.env` → `BACKEND_HTTP_PORT`) |
| 8001 | ML API |
| 8082 | Spark Master UI |
| 5432 | PostgreSQL |

Если порт занят, в корне создайте `.env`:

```
BACKEND_HTTP_PORT=8088
```

---

## 2. Запуск и демонстрация всех частей

### Шаг 1 — поднять стек

```bash
cd Diplom
docker compose ps
docker compose logs -f antifraud-ml
```

Дождитесь окончания обучения и старта Uvicorn (`Application startup complete`).

### Шаг 2 — Frontend + Backend + ML

1. Откройте http://localhost:3000
2. Вход: `user@example.com` / `password`
3. Создайте платёж — в таблице сразу появятся **ML p(fraud)** и **ML фрод**
4. Подождите **10–15 секунд**, обновите страницу — заполнятся **Spark** и **Spark фрод**

При `ml_is_fraud = true` статус транзакции: **FRAUD_BLOCKED** (платёж не уходит в «банк»).

### Шаг 3 — ML отдельно

```bash
curl -s http://localhost:8001/health
```

Ожидается `model_loaded: true` после первого обучения.

### Шаг 4 — Big Data (Spark)

- Spark UI: http://localhost:8082
- Логи: `docker compose logs -f antifraud-spark-job`
- SQL:

```bash
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT id, ml_fraud_score, ml_is_fraud, spark_fraud_score, spark_is_fraud, spark_processed FROM transactions ORDER BY id DESC LIMIT 5;"
```

### Шаг 5 — админ (опционально)

- http://localhost:3000/admin — `admin@example.com` / `admin123`
- Бенчмарк вызывает **только ML**; для Spark смотрите логи `antifraud-spark-job`

### Чеклист перед показом

- [ ] `curl -s http://localhost:8088/actuator/health` → UP
- [ ] `curl -s http://localhost:8001/health` → model_loaded
- [ ] Платёж в UI → ML-колонки заполнены
- [ ] Через 15 с → Spark-колонки заполнены, `spark_processed = true` в БД
- [ ] http://localhost:8082 открывается

---

## 3. Типичные проблемы

- **Долгий первый `docker compose build`** (20+ мин из‑за `npm install` во frontend) — нормально для первого раза.
- **ML degraded** — смотреть `docker compose logs antifraud-ml` до конца `train.py`.
- **Пустые колонки Spark** — подождать 5–15 с; проверить `docker compose ps antifraud-spark-job`.
- **ML всегда 0 в UI** — убедиться, что backend пересобран: сумма платежа должна попадать в признак Amount; для фрода — переключатель «подозрительный профиль».
- **Платёж больше баланса** — ожидаемый отказ 400; начальный баланс seed-user 10 000 USD, это не лимит одной операции.
- **Заморозка Spark** — `fraud_frozen` при `spark_is_fraud` и score ≥ 0.9; разбан в `/admin`.
- **`antifraud-spark-job` Exited (1)`, в логах `.ivy2/cache` / `FileNotFoundException`** — пересобрать Spark-образ: `docker compose build spark-master spark-worker antifraud-spark-job && docker compose up -d spark-master spark-worker antifraud-spark-job` (JDBC встроен в образ, без `--packages` при старте).
- **Новая регистрация** — пароль: ≥8 символов, цифра, спецсимвол; для демо используйте seed-аккаунты.

---

Подробное описание архитектуры, сравнения антифродов и датасетов: [NIR_PROJECT_DESCRIPTION.md](NIR_PROJECT_DESCRIPTION.md).
