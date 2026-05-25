# Руководство по тестированию и демонстрации

> Документ для живой демонстрации комиссии. Содержит точные команды curl,
> ожидаемые ответы и сценарии проверки всех ключевых возможностей системы.
> Порт backend по умолчанию: **8088** (задан в `.env`).

---

## 0. Запуск стека

```bash
cd ~/Diplom

# Основной стек (postgres + backend + antifraud-ml + spark + frontend)
docker compose up -d

# Проверка готовности всех сервисов
bash scripts/check-demo.sh
```

Ожидаемый вывод `check-demo.sh`: все сервисы отвечают HTTP 200.

**Время готовности после `docker compose up -d`:**
- PostgreSQL: ~10 сек
- Backend (Spring Boot): ~60–90 сек (Flyway миграции + JVM прогрев)
- antifraud-ml (обучение модели): ~2–5 мин (первый запуск)
- Frontend: ~10 сек

Дождаться, пока все healthcheck перейдут в `healthy`:
```bash
docker compose ps
```

---

## 1. Сценарий 1: Регистрация пользователя

```bash
curl -s -X POST http://localhost:8088/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@test.com","password":"Demo@12345"}' | jq .
```

**Ожидаемый ответ (HTTP 200):**
```json
{
  "id": 1,
  "email": "demo@test.com",
  "role": "USER"
}
```

**Демонстрация политики паролей (HTTP 400):**
```bash
curl -s -X POST http://localhost:8088/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"bad@test.com","password":"12345"}' | jq .
```
Ожидаемый ответ: `{"error":"password_policy: минимум 8 символов, 1 цифра и 1 спецсимвол"}`

---

## 2. Сценарий 2: Логин и получение JWT

```bash
TOKEN=$(curl -s -X POST http://localhost:8088/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@test.com","password":"Demo@12345"}' | jq -r '.token')

echo "JWT: $TOKEN"
```

**Ожидаемый ответ (HTTP 200):**
```json
{"token":"eyJhbGciOiJIUzI1NiJ9..."}
```

Переменная `$TOKEN` используется во всех последующих запросах.

**Проверка профиля:**
```bash
curl -s http://localhost:8088/api/auth/me \
  -H "Authorization: Bearer $TOKEN" | jq .
```

---

## 3. Сценарий 3: Легитимный платёж

```bash
curl -s -X POST http://localhost:8088/api/transactions \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 49.99,
    "merchant": "Amazon",
    "features": null
  }' | jq .
```

`features: null` → backend использует `FeatureGenerator.randomLegitLike()` — случайный
вектор, не похожий на фрод.

**Ожидаемый ответ (HTTP 200):**
```json
{
  "id": 1,
  "status": "COMPLETED",
  "mlFraudScore": 0.023,
  "mlIsFraud": false,
  "amount": 49.99
}
```

---

## 4. Сценарий 4: Фродовый платёж

Вектор признаков со смещёнными V1–V28 (паттерн мошенничества из `train.py:28`):

```bash
# Генерируем вектор с большими значениями V1-V28 (имитация фрода) и высокой суммой
FRAUD_FEATURES='[3.2,2.8,-1.5,4.1,2.9,-0.8,3.5,1.2,2.7,3.0,2.1,-2.3,3.8,1.7,2.5,-1.9,3.3,2.0,1.5,-0.5,2.8,3.1,-1.2,2.4,1.8,-0.7,3.6,2.2,15000.0,50000.0]'

curl -s -X POST http://localhost:8088/api/transactions \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{
    \"amount\": 15000.00,
    \"merchant\": \"SuspiciousMerchant\",
    \"features\": $FRAUD_FEATURES
  }" | jq .
```

**Ожидаемый ответ (HTTP 200, транзакция заблокирована):**
```json
{
  "id": 2,
  "status": "FRAUD_BLOCKED",
  "mlFraudScore": 0.97,
  "mlIsFraud": true,
  "bankStatus": "NOT_ATTEMPTED"
}
```

**Что показать комиссии**: `bankStatus: NOT_ATTEMPTED` — Backend не обращался к банку,
потому что ML заблокировал транзакцию на первом этапе.

---

## 5. Сценарий 5: Просмотр аудит-лога (требует роль ADMIN)

Сначала создать ADMIN-пользователя напрямую в БД:

```bash
docker compose exec postgres psql -U gateway -d gateway -c \
  "UPDATE users SET role='ADMIN' WHERE email='demo@test.com';"
```

Перелогиниться (получить новый токен с ролью ADMIN):
```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8088/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@test.com","password":"Demo@12345"}' | jq -r '.token')
```

Просмотр аудит-лога:
```bash
curl -s http://localhost:8088/api/admin/audit \
  -H "Authorization: Bearer $ADMIN_TOKEN" | jq '.[:5]'
```

**Ожидаемый ответ**: массив событий с полями `eventTime`, `action` (AUTH_LOGIN, TX_CREATE),
`userEmail`, `remoteIp`, `statusCode`.

---

## 6. Сценарий 6: Демонстрация блокировки аккаунта

```bash
# 5 неверных паролей подряд → аккаунт блокируется на 15 минут
for i in 1 2 3 4 5; do
  echo "Попытка $i:"
  curl -s -X POST http://localhost:8088/api/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"demo@test.com","password":"WRONG"}' | jq .error
done

# 6-я попытка → HTTP 423 Locked
echo "Попытка 6 (ожидаем 423):"
curl -s -o /dev/null -w "%{http_code}" \
  -X POST http://localhost:8088/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo@test.com","password":"WRONG"}'
```

Ожидаемый последний вывод: `423`

---

## 7. Сценарий 7: Демонстрация Rate Limiting

```bash
# 6 быстрых POST /login → 6-й возвращает 429 Too Many Requests
for i in $(seq 1 6); do
  HTTP_CODE=$(curl -s -o /dev/null -w "%{http_code}" \
    -X POST http://localhost:8088/api/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"x@x.com","password":"x"}')
  echo "Запрос $i: HTTP $HTTP_CODE"
done
```

Ожидаемый вывод последних строк:
```
Запрос 5: HTTP 401
Запрос 6: HTTP 429
```

---

## 8. Сценарий 8: Spark-батч (вторая линия антифрода)

```bash
# Добавить несколько транзакций (spark_processed = false по умолчанию)
for i in 1 2 3; do
  curl -s -X POST http://localhost:8088/api/transactions \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{"amount":100.0,"merchant":"Test"}' > /dev/null
done

# Подождать 5–10 секунд (BATCH_SECONDS=5)
echo "Ждём Spark-батч..."
sleep 10

# Проверить, что spark_processed = true
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT id, amount, ml_is_fraud, spark_is_fraud, spark_processed FROM transactions ORDER BY id DESC LIMIT 5;"
```

Ожидаемый вывод: `spark_processed = t` (true) у последних транзакций.

---

## 9. Сценарий 9: Демонстрация идемпотентности (после Redis-интеграции)

```bash
KEY="demo-key-$(date +%s)"

# Первый запрос создаёт транзакцию
curl -s -X POST http://localhost:8088/api/transactions \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $KEY" \
  -d '{"amount":200.0,"merchant":"Store"}' | jq '{id,status}'

# Повторный запрос (тот же ключ) — возвращает кэшированный ответ БЕЗ новой транзакции
curl -s -X POST http://localhost:8088/api/transactions \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: $KEY" \
  -d '{"amount":200.0,"merchant":"Store"}' | jq '{id,status}'
```

**Ожидаемый вывод**: оба запроса возвращают **один и тот же** `id` — вторая транзакция
не создана.

---

## 10. Сценарий 10: Эксперимент ML vs Spark

```bash
cd ~/Diplom/experiment
source .venv/bin/activate

python src/run_experiment.py
```

**Что показать комиссии после выполнения (~1 мин):**
```bash
# Сравнительная таблица
cat results/comparison.csv | column -t -s','

# Открыть графики
ls results/*.png
# → roc_curves.png, confusion_matrices.png, metrics_bars.png,
#   latency_distribution.png, throughput_vs_batch.png
```

---

## 11. Полезные команды для отладки

```bash
# Логи backend
docker compose logs backend --tail=50

# Логи ML-сервиса
docker compose logs antifraud-ml --tail=30

# Логи Spark job
docker compose logs antifraud-spark-job --tail=50

# Все транзакции в БД
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT id, amount, status, ml_is_fraud, spark_is_fraud FROM transactions ORDER BY id DESC LIMIT 10;"

# Аудит-события
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT event_time, action, user_email, status_code FROM audit_events ORDER BY id DESC LIMIT 10;"

# Перезапуск одного сервиса
docker compose restart backend
```

---

## 12. Чек-лист перед демонстрацией

- [ ] `docker compose ps` → все сервисы `healthy`
- [ ] `bash scripts/check-demo.sh` → всё зелёное
- [ ] `TOKEN` записан (шаг 2)
- [ ] Один легитимный платёж прошёл (статус COMPLETED)
- [ ] Один фродовый платёж заблокирован (статус FRAUD_BLOCKED)
- [ ] Аудит-лог показывает события
- [ ] Эксперимент запущен, результаты в `experiment/results/`
- [ ] Ноутбук подключён к питанию (Spark потребляет CPU)
