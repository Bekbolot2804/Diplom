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

**Через UI (рекомендуется):** http://localhost:3000 → «Обычный платёж», сумма 49.99 → «Оплатить».
В шапке отображается баланс. Сумма из формы подставляется в признак Amount для ML.

**Через API:**

```bash
curl -s -X POST http://localhost:8088/api/transactions \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 49.99,
    "merchant": "Amazon"
  }' | jq .
```

Без `features` → случайный легитимный вектор V1–V28; **Amount (индекс 28) = сумма платежа**.
Платёж отклоняется с HTTP 400, если `amount` > баланса счёта.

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

При успешном платеже в UI отображается сообщение «Платёж успешно создан.»

---

## 4. Сценарий 4: Фродовый платёж

**Через UI:** переключатель «Демо: подозрительный профиль» → «Оплатить» (часто `FRAUD_BLOCKED`).

**Через API** — вектор со смещёнными V1–V28 (паттерн из `train.py`):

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

**Уведомление в UI:** если фродовый платёж отправлен через API при открытой странице «Транзакции»
(http://localhost:3000), после ответа с `FRAUD_BLOCKED` появляется красное сообщение:
«Транзакция заблокирована антифродом (ML)…» (см. `TransactionsPage.tsx`).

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

## 8.1. Сценарий: заморозка счёта по Spark + разбан admin

1. USER: провести платёж с «Демо: подозрительный профиль» или дождаться Spark `spark_is_fraud=да` и `spark_fraud_score >= 0.9`.
2. Подождать 5–15 с, обновить страницу — при срабатывании порога в шапке «заморожен».
3. USER: новый платёж → сообщение о заморозке (HTTP 403).
4. ADMIN: `admin@example.com` / `Admin@12345` → http://localhost:3000/admin → «Разблокировать».
5. USER: платёж снова доступен.

Проверка в БД:

```bash
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT email, fraud_frozen, fraud_frozen_reason FROM users WHERE email='user@example.com';"
```

---

## 8.1.1. Админ: сброс баланса и удаление тестового USER

Для повторного прогона ПМИ без `docker compose down -v`:

1. Вход `admin@example.com` / `admin123` → http://localhost:3000/admin
2. В таблице пользователей: ввести баланс (например `10000`) → **Сохранить** для `user@example.com` / `mltest@demo.com`
3. Для лишних аккаунтов (`pmi-user@test.com` и т.п.) → **Удалить** (кнопка только у USER; ADMIN удалить нельзя)

API:

```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8088/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"admin123"}' | jq -r '.token')

curl -s -X POST "http://localhost:8088/api/admin/users/1/balance" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"balance":10000}' | jq .

curl -s -o /dev/null -w "%{http_code}" -X DELETE "http://localhost:8088/api/admin/users/5" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

---

## 8.2. Сценарий: P2P-перевод между пользователями

Для перевода нужны **два** аккаунта с ролью `USER`. После миграции V7 в seed: `user@example.com` и `mltest@demo.com` (пароль `password`). Либо зарегистрируйте второго вручную:

```bash
curl -s -X POST http://localhost:8088/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"peer@demo.com","password":"Peer@12345"}' | jq .
```

**UI (два браузера или сессии):**

1. Вход `user@example.com` / `password` → http://localhost:3000
2. Карточка **«Перевод пользователю»** → в списке выбрать `peer@demo.com`, сумма `100`, профиль «Обычный перевод» → **Перевести**
3. В **Истории**: строка «Перевод →» с контрагентом `peer@demo.com`, статус `COMPLETED`; баланс в шапке −100
4. Вход `peer@demo.com` / `Peer@12345` → история «Перевод ←» от `user@example.com`, баланс +100

**Демо ML-блок на переводе:** «Демо: подозрительный профиль» → `FRAUD_BLOCKED`, балансы не меняются.

**curl (от имени отправителя):**

```bash
TOKEN_A=$(curl -s -X POST http://localhost:8088/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"password"}' | jq -r '.token')

# Список получателей (без себя, только USER)
curl -s http://localhost:8088/api/transfers/recipients \
  -H "Authorization: Bearer $TOKEN_A" | jq .

# recipientUserId — id из списка (например 2)
curl -s -X POST http://localhost:8088/api/transfers \
  -H "Authorization: Bearer $TOKEN_A" \
  -H "Content-Type: application/json" \
  -d '{"recipientUserId":2,"amount":50.0}' | jq '{id,txType,status,counterpartyEmail,bankStatus}'
```

Проверка в БД (пара исходящая/входящая с одним `transfer_pair_id`):

```bash
docker compose exec postgres psql -U gateway -d gateway -c \
  "SELECT id, tx_type, amount, counterparty_email, transfer_pair_id, status FROM transactions WHERE tx_type LIKE 'TRANSFER%' ORDER BY id DESC LIMIT 4;"
```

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

# Логи Spark job (при Exited (1) и .ivy2 в логах — пересобрать antifraud-spark)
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
- [ ] Один легитимный платёж из UI (статус COMPLETED), баланс в шапке
- [ ] Фрод из UI («подозрительный профиль») или curl — FRAUD_BLOCKED
- [ ] Платёж > баланса отклоняется (400)
- [ ] (опционально) Spark freeze + admin unfreeze
- [ ] Аудит-лог показывает события
- [ ] Эксперимент запущен, результаты в `experiment/results/`
- [ ] Ноутбук подключён к питанию (Spark потребляет CPU)
