# База данных и транзакции

> Документ для ответов профессору БД. Охватывает: схему БД, ACID-гарантии в PostgreSQL 16,
> уровни изоляции, потенциальные гонки данных, индексы и полную диаграмму платёжной транзакции.

---

## 1. Схема базы данных

Версионирование схемы — **Flyway 9.x** (миграции `V1__init.sql` → `V4__user_lockout.sql`).

```mermaid
erDiagram
    users {
        BIGSERIAL id PK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        INTEGER failed_attempts
        TIMESTAMPTZ locked_until
        TIMESTAMPTZ created_at
    }
    accounts {
        BIGSERIAL id PK
        BIGINT user_id FK
        NUMERIC_18_2 balance
        VARCHAR currency
        TIMESTAMPTZ created_at
    }
    transactions {
        BIGSERIAL id PK
        BIGINT account_id FK
        NUMERIC_18_2 amount
        VARCHAR merchant
        TEXT features_json
        VARCHAR status
        VARCHAR bank_status
        FLOAT ml_fraud_score
        BOOLEAN ml_is_fraud
        FLOAT spark_fraud_score
        BOOLEAN spark_is_fraud
        BOOLEAN spark_processed
        TIMESTAMPTZ created_at
    }
    fraud_scores {
        BIGSERIAL id PK
        BIGINT transaction_id FK
        VARCHAR source
        FLOAT score
        BOOLEAN is_fraud
        TEXT details_json
        TIMESTAMPTZ created_at
    }
    audit_events {
        BIGSERIAL id PK
        TIMESTAMPTZ event_time
        VARCHAR user_email
        VARCHAR action
        VARCHAR method
        VARCHAR uri
        VARCHAR remote_ip
        VARCHAR user_agent
        INTEGER status_code
        TEXT details
    }
    benchmark_runs {
        BIGSERIAL id PK
        VARCHAR name
        BIGINT transaction_count
        BIGINT duration_ms
        FLOAT throughput_tps
        FLOAT ml_avg_latency_ms
        FLOAT ml_p95_latency_ms
        TEXT spark_note
        TEXT extra_json
        TIMESTAMPTZ created_at
    }

    users ||--o{ accounts : "1:N"
    accounts ||--o{ transactions : "1:N"
    transactions ||--o{ fraud_scores : "1:N"
```

### Описание таблиц

| Таблица | Назначение | Версия миграции |
|---------|-----------|----------------|
| `users` | Зарегистрированные пользователи; пароли — BCrypt hash | V1 + V4 |
| `accounts` | Платёжные счета; баланс в `NUMERIC(18,2)` (без ошибок IEEE 754) | V1 |
| `transactions` | Каждый платёжный запрос; поля `ml_*` и `spark_*` — вердикты двух систем | V1 |
| `fraud_scores` | Детализированные вердикты; `source` = `'ML'` или `'SPARK'` | V1 |
| `audit_events` | Append-only лог HTTP-запросов (ФСТЭК, мера РСБ.1) | V3 |
| `benchmark_runs` | Результаты нагрузочных тестов JMeter | V1 |

---

## 2. ACID в PostgreSQL 16

### 2.1 Что означает ACID

| Свойство | Гарантия | Реализация в Postgres |
|----------|----------|-----------------------|
| **Atomicity** | Транзакция либо применяется целиком, либо откатывается | MVCC + WAL (Write-Ahead Log) |
| **Consistency** | После транзакции БД переходит из одного корректного состояния в другое | Foreign Key, CHECK, NOT NULL + бизнес-логика |
| **Isolation** | Параллельные транзакции не видят промежуточных состояний друг друга | MVCC + уровни изоляции |
| **Durability** | Зафиксированная транзакция сохраняется даже при сбое | WAL flush, fsync |

### 2.2 Уровни изоляции в Postgres

Postgres поддерживает 4 уровня, реализованных через MVCC (Multi-Version Concurrency Control):

| Уровень | Postgres SQL | Защищает от | Аномалии, допустимые |
|---------|-------------|-------------|---------------------|
| **Read Uncommitted** | `SET TRANSACTION ISOLATION LEVEL READ UNCOMMITTED` | — | Dirty read (Postgres всё равно даёт RC) |
| **Read Committed** | `SET TRANSACTION ISOLATION LEVEL READ COMMITTED` | Dirty reads | Non-repeatable reads, Phantom reads |
| **Repeatable Read** | `SET TRANSACTION ISOLATION LEVEL REPEATABLE READ` | Dirty + Non-repeatable reads | Phantom reads (Postgres тут сильнее стандарта — блокирует и фантомы) |
| **Serializable** | `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE` | Все аномалии (SSI — Serializable Snapshot Isolation) | — |

### 2.3 Текущий уровень изоляции в проекте

Все `@Transactional` в коде используют **дефолтный уровень — `READ_COMMITTED`**.

```java
// backend/src/main/java/com/gateway/service/TransactionService.java:45
@Transactional
public Transaction createPayment(Long accountId, BigDecimal amount, ...)
```

Spring Boot + Hibernate + PostgreSQL: без явного `isolation = Isolation.REPEATABLE_READ`
используется `READ_COMMITTED` как дефолт JDBC-соединения Postgres.

**Что это означает на практике**: каждый оператор `SELECT` внутри одной транзакции
видит последнюю зафиксированную строку на момент **выполнения конкретного SELECT**,
а не на момент начала транзакции. Это достаточно для большинства web-сервисов,
но создаёт риски при параллельном изменении одной строки.

---

## 3. Потенциальные гонки данных (честный анализ)

### 3.1 Lost Update на балансе счёта

**Где**: `TransactionService.createPayment()` (строки 71–77 `TransactionService.java`).

```java
var account = accountRepository.findById(accountId).orElseThrow();  // SELECT
// ... ML-вызов (~5-50мс) ...
account.setBalance(account.getBalance().subtract(amount));           // SET
accountRepository.save(account);                                     // UPDATE
```

**Проблема**: если два потока одновременно читают `balance = 1000`, каждый вычитает свою сумму
и сохраняет, то одно из двух списаний будет потеряно (classic lost update).

**Текущее состояние**: защиты нет. Для учебного проекта с одним инстансом и умеренной нагрузкой
риск минимален, но в production обязательно исправить.

**Способы защиты**:

| Подход | SQL/JPA | Что даёт |
|--------|---------|---------|
| **Pessimistic Lock** | `SELECT ... FOR UPDATE` через `@Lock(LockModeType.PESSIMISTIC_WRITE)` | Полная гарантия, но снижает параллелизм |
| **Optimistic Lock** | `@Version` на `Account.version`, Spring выбросит `OptimisticLockException` при конфликте | Высокий параллелизм, retry-логика у клиента |
| **Уровень REPEATABLE_READ** | `@Transactional(isolation = Isolation.REPEATABLE_READ)` | Предотвращает non-repeatable read, но не lost update без явной блокировки |

**Идемпотентный ключ (Redis)**: добавленный в данном проекте `Idempotency-Key` закрывает
проблему **двойного списания при ретрае** (клиент послал запрос дважды), но не гонку параллельных запросов.

### 3.2 Double-spend при ретрае клиента

**Где**: `POST /api/transactions` без заголовка `Idempotency-Key`.

**Проблема**: таймаут сети → клиент повторяет запрос → два платежа в БД.

**Решение**: Redis-ключ `idempotency:{key}` с TTL 24 ч, хранящий сериализованный ответ.
Повторный запрос с тем же ключом возвращает кэшированный ответ без создания новой транзакции.

### 3.3 Гонка в Spark-батче

**Где**: `antifraud-spark/streaming_job.py` — читает `WHERE spark_processed = false LIMIT 5000`.

**Проблема при нескольких воркерах**: два Spark-job параллельно читают одни и те же 5000 строк,
оба обрабатывают их и записывают `spark_processed = true` — двойная обработка.

**Решение в production**: `SELECT ... FOR UPDATE SKIP LOCKED` (доступно в Postgres 9.5+) или
добавление поля `spark_batch_id` — занять батч атомарным `UPDATE ... SET spark_batch_id = :id WHERE spark_batch_id IS NULL LIMIT 5000 RETURNING id`.

В текущем проекте используется один `antifraud-spark-job`, поэтому гонки нет.

---

## 4. Индексы и их обоснование

Из `V1__init.sql`:

```sql
CREATE INDEX idx_transactions_account ON transactions (account_id);
CREATE INDEX idx_transactions_created ON transactions (created_at);
CREATE INDEX idx_transactions_spark   ON transactions (spark_processed)
    WHERE spark_processed = FALSE;
```

| Индекс | Тип | Запрос, который ускоряет | Обоснование |
|--------|-----|--------------------------|-------------|
| `idx_transactions_account` | B-Tree | `WHERE account_id = ?` | `TransactionService.listForAccount()` — вывод истории платежей пользователя |
| `idx_transactions_created` | B-Tree | `ORDER BY created_at DESC` | Пагинация транзакций, временные диапазоны |
| `idx_transactions_spark` | Partial Index на `spark_processed = FALSE` | `WHERE spark_processed = false` | Spark-job читает только необработанные; partial index в разы меньше полного и не замедляет INSERT |
| `idx_audit_user` | B-Tree | `WHERE user_email = ?` | Фильтрация аудит-лога по пользователю (AdminController) |
| `idx_audit_time` | B-Tree | `WHERE event_time BETWEEN ? AND ?` | Отчёты по временному диапазону |
| `idx_audit_action` | B-Tree | `WHERE action = ?` | Поиск всех AUTH_LOGIN, TX_CREATE и т.д. |

**Почему `NUMERIC(18,2)` для баланса, а не `FLOAT`**: `FLOAT` и `DOUBLE PRECISION` имеют
ошибки представления (IEEE 754): `0.1 + 0.2 ≠ 0.3`. `NUMERIC` — точная десятичная арифметика
без округления, обязательна для финансовых расчётов.

---

## 5. Полная диаграмма платёжной транзакции

```mermaid
sequenceDiagram
    participant C as Client (Browser/curl)
    participant B as Backend (Spring Boot)
    participant ML as antifraud-ml (FastAPI)
    participant DB as PostgreSQL 16
    participant SP as antifraud-spark (Spark Job)

    C->>B: POST /api/transactions {amount, merchant, features}
    Note over B: @Transactional(READ_COMMITTED) start

    B->>DB: SELECT account WHERE id=? (READ_COMMITTED)
    DB-->>B: account {balance=1000}

    B->>ML: POST /predict {features[30]}
    Note over ML: RandomForest/XGBoost predict_proba()
    ML-->>B: {fraudProbability=0.97, isFraud=true, model="xgboost"}

    alt ML verdict: FRAUD
        B->>DB: INSERT transactions {status=FRAUD_BLOCKED, ml_fraud_score=0.97}
        B->>DB: INSERT fraud_scores {source=ML, score=0.97, is_fraud=true}
        DB-->>B: transaction.id
        B-->>C: 200 OK {status=FRAUD_BLOCKED}
    else ML verdict: LEGIT
        B->>DB: INSERT transactions {status=PENDING}
        B->>DB: BankEmulator.processPayment()
        Note over B: Случайный ответ SUCCESS/FAIL (эмулятор)
        alt Bank: SUCCESS
            B->>DB: UPDATE accounts SET balance=balance-amount
            B->>DB: UPDATE transactions SET status=COMPLETED
        else Bank: FAIL
            B->>DB: UPDATE transactions SET status=FAILED
        end
        B->>DB: INSERT fraud_scores {source=ML, score=..., is_fraud=false}
        DB-->>B: committed
        B-->>C: 200 OK {status=COMPLETED/FAILED}
    end

    Note over SP: Каждые 5 секунд (BATCH_SECONDS)
    SP->>DB: SELECT id,amount,features_json WHERE spark_processed=false LIMIT 5000
    DB-->>SP: batch rows
    Note over SP: KMeans k=2 fit+predict (Spark MLlib)
    SP->>DB: UPDATE transactions SET spark_fraud_score=?, spark_is_fraud=?, spark_processed=true
```

### Ключевые точки диаграммы для объяснения комиссии

1. **Синхронный ML-вызов** происходит внутри `@Transactional` до записи транзакции. Если ML
   сервис недоступен — запрос падает с 5xx, транзакция не создаётся (атомарность).

2. **Spark работает асинхронно** — отдельный процесс, не блокирует клиента. Результат Spark
   доступен через 5–15 секунд после платежа.

3. **Два источника вердикта** (`fraud_scores.source`): ML — первичный гейт в real-time;
   Spark — вторичный ретроспективный аудит.

4. **`features_json`** сохраняется в БД, чтобы воспроизвести решение ML при аудите.

---

## 6. Миграции Flyway

| Файл | Изменение |
|------|-----------|
| `V1__init.sql` | Создание всех основных таблиц и индексов |
| `V2__seed.sql` | Тестовые данные для разработки |
| `V3__audit_events.sql` | Таблица `audit_events` (ФСТЭК РСБ.1) |
| `V4__user_lockout.sql` | Колонки `failed_attempts`, `locked_until` в `users` (ФСТЭК ИАФ.2) |

Flyway применяет миграции **последовательно, идемпотентно** при каждом старте Spring Boot.
Откат через Flyway Pro (не используется); для rollback — ручная миграция `V5__rollback_...`.

---

## 7. Почему PostgreSQL, а не другие СУБД

| Альтернатива | Почему не выбрана |
|--------------|-------------------|
| MySQL/MariaDB | Отсутствие SSI (Serializable Snapshot Isolation), слабее поддержка `FOR UPDATE SKIP LOCKED` |
| MongoDB | Не ACID по умолчанию (multi-document transactions добавлены в 4.0, но overhead), NoSQL не нужен для строгой схемы финансовых данных |
| H2 (in-memory) | Используется только в тестах (`scope=test` в pom.xml), не для production |
| CockroachDB | Избыточно для прототипа; PostgreSQL-совместим, но отдельное развёртывание |
| TimescaleDB | Подходит для временных рядов транзакций, рассматривался; для данного объёма избыточен |

PostgreSQL 16 (Alpine) — Industry standard для финансовых сервисов в РФ и мире.
