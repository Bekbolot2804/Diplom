# Подготовка к защите ВКР

Дорожная карта подготовки: что прочитать, что показать, какие цифры держать в голове. Цель — за один день привести себя в состояние «спросят что угодно — отвечу».

Содержание:
1. Порядок чтения за 1 день
2. Файлы исходников: где что лежит
3. Шпаргалка по технологиям
4. Демо-сценарий на ноутбуке (10–12 минут)
5. Чек-лист накануне защиты
6. Ключевые цифры наизусть
7. Самопроверка: 10 быстрых вопросов
8. Команды для пуша в новую ветку

---

## 1. Порядок чтения за 1 день (приоритизировано)

Уровни приоритета: **P0** — без этого не выходить на защиту, **P1** — нужно понимать в общих чертах, **P2** — для уверенности в редких вопросах.

### P0 — обязательно, наизусть

| Документ | Что взять |
|---|---|
| [Zadanie_VKR_2025.md](Zadanie_VKR_2025.md) | Точная формулировка задания. |
| [TZ_GOST.md](TZ_GOST.md) | Кафедральное ТЗ: что обещали — что сделали. |
| [DEFENSE_QA.md](DEFENSE_QA.md) | Готовые ответы на типовые вопросы комиссии. |
| [ADVISOR_TALKING_POINTS.md](ADVISOR_TALKING_POINTS.md) | Тезисы устного доклада. |
| [NIR.md](NIR.md) | Введение, §1, заключение — теория и сравнение методов. |
| [User_Guide.md](User_Guide.md) | Порядок работы с UI для живой демонстрации. |
| [PMI.md](PMI.md) | Таблица испытаний — могут спросить, как тестировали. |
| [../README.md](../README.md) | Команды запуска, порты, seed-аккаунты. |

### P1 — нужно понимать в общих чертах

| Документ | Что взять |
|---|---|
| [Practika.md](Practika.md) | Что входило в преддипломную практику. |
| [EXPERIMENT_REPORT.md](EXPERIMENT_REPORT.md) | Офлайн-сравнение RandomForest / XGBoost / MLP. |
| [METRICS_AND_FEATURES.md](METRICS_AND_FEATURES.md) | Признаковое пространство и метрики. |
| [SECURITY_FSTEC.md](SECURITY_FSTEC.md), [FSTEC_security_passport.md](FSTEC_security_passport.md), [FSTEC_threat_model.md](FSTEC_threat_model.md) | Меры ИБ под ФСТЭК. |
| [DB_AND_TRANSACTIONS.md](DB_AND_TRANSACTIONS.md) | Модель данных, миграции. |
| [DEMO_AND_TRANSFER.md](DEMO_AND_TRANSFER.md) | План демо и переноса стенда на ноутбук. |

### P2 — для уверенности в редких вопросах

- [TESTING_GUIDE.md](TESTING_GUIDE.md) — техническая проверка через curl.
- [DATASET.md](DATASET.md), [DOMAIN_ANALYSIS.md](DOMAIN_ANALYSIS.md).
- [NIR_PROJECT_DESCRIPTION.md](NIR_PROJECT_DESCRIPTION.md).

---

## 2. Файлы исходников: где что лежит

Сгруппировано по технологиям. На защите при сложном вопросе откройте именно этот файл и комментируйте по коду — это всегда производит впечатление.

### Backend (Java / Spring Boot 3) — `backend/`

| Файл | За что отвечает |
|---|---|
| `backend/src/main/java/com/gateway/security/SecurityConfig.java` | Spring Security, CORS, открытые/закрытые эндпойнты. |
| `backend/src/main/java/com/gateway/security/JwtAuthFilter.java` | Извлечение JWT, проверка подписи, чтение роли из БД. |
| `backend/src/main/java/com/gateway/service/AuthService.java` | Регистрация, логин, политика пароля (≥8 + цифра + спецсимвол), блокировка после 5 попыток на 15 минут. |
| `backend/src/main/java/com/gateway/service/TransactionService.java` | Обработка платежа: вызов ML → COMPLETED / FRAUD_BLOCKED. |
| `backend/src/main/java/com/gateway/service/TransferService.java` | P2P-перевод (атомарный, ML только на исходящей). |
| `backend/src/main/java/com/gateway/service/AdminUserService.java` | Админ: правка баланса, удаление USER, разморозка. |
| `backend/src/main/java/com/gateway/ml/MlClient.java` | HTTP-клиент к FastAPI (`/predict`). |
| `backend/src/main/java/com/gateway/web/IdempotencyFilter.java` | Redis-идемпотентность для `/api/payments` и `/api/transfers`. |
| `backend/src/main/java/com/gateway/service/FeatureGenerator.java` | Формирование вектора признаков (V1–V28 + сумма). |
| `backend/src/main/resources/db/migration/` | Миграции Flyway V1..V7 (включая `V5__fraud_freeze.sql`, `V6__p2p_transfer.sql`, `V7__p2p_peer_seed.sql`). |
| `backend/src/main/resources/application.yml` | Конфиг: порты, JWT, пороги Spark, идемпотентность, эмуляция банка. |

### ML (Python / FastAPI) — `antifraud-ml/`

| Файл | За что отвечает |
|---|---|
| `antifraud-ml/train.py` | Обучение модели, метрики, сериализация в joblib. |
| `antifraud-ml/app/` | FastAPI `/predict`, `/health`, загрузка модели. |

### Spark (PySpark + MLlib) — `antifraud-spark/`

| Файл | За что отвечает |
|---|---|
| `antifraud-spark/streaming_job.py` | KMeans, JDBC-чтение, psycopg2-UPDATE, заморозка счёта. |
| `antifraud-spark/submit.sh` | `spark-submit` запуск задания. |

### Frontend (React + TS) — `frontend/`

| Файл | За что отвечает |
|---|---|
| `frontend/src/App.tsx`, `frontend/src/UserContext.tsx` | JWT, `refreshMe()` после операций. |
| `frontend/src/pages/LoginPage.tsx` | Вход/регистрация, политика пароля. |
| `frontend/src/pages/TransactionsPage.tsx` | Платёж, P2P-перевод, история с ML/Spark. |
| `frontend/src/pages/AdminPage.tsx` | Управление пользователями + бенчмарк ML. |
| `frontend/src/api.ts` | HTTP-клиент к backend. |

### Инфраструктура

| Файл | За что отвечает |
|---|---|
| `docker-compose.yml` | Все сервисы, переменные окружения, healthchecks. |
| `.env.example`, `.env` | Параметры запуска. |
| `scripts/check-demo.sh` | Smoke-проверка стенда. |

---

## 3. Шпаргалка по технологиям

Одна фраза на каждую — на случай вопроса «что это и зачем».

- **Spring Boot 3 + Spring Security** — backend, JWT-аутентификация, фильтры безопасности.
- **PostgreSQL 16 + Flyway** — основное хранилище и версионируемые миграции схемы.
- **Redis 7** — кэш идемпотентности: повторный запрос с тем же `Idempotency-Key` возвращает прежний ответ, второй платёж не создаётся.
- **FastAPI + scikit-learn (joblib)** — синхронный ML-контур; время инференса 1–5 мс.
- **Apache Spark 3.5 / PySpark + MLlib KMeans** — асинхронный кластерный анализ накопленных транзакций; `psycopg2` пишет `spark_score` и `fraud_frozen` обратно.
- **React + TypeScript + Vite + nginx** — SPA, nginx-прокси `/api/*` на backend.
- **Docker Compose v2** — оркестрация локального стенда (один `docker compose up -d`).
- **JWT (RFC 7519)** — bearer-токен; подписан симметричным ключом `APP_JWT_SECRET`, TTL 24 ч.
- **Token Bucket / Rate Limiting** — защита от brute-force и DDoS прикладного уровня.
- **Append-only аудит** — журнал событий без `UPDATE`/`DELETE` для регулятора.

---

## 4. Демо-сценарий на ноутбуке (10–12 минут)

Скрипт «одной непрерывной демонстрацией». Для каждого шага — что делать и что сказать.

| # | Время | Действие | Что показать комиссии |
|---|---|---|---|
| 1 | 1 мин | `docker compose up -d` → `docker compose ps` | Все 6 сервисов в `healthy`. |
| 2 | 1 мин | Открыть `http://localhost:3000`, войти `user@example.com / password` | Шапка: email, роль USER, баланс. |
| 3 | 1 мин | Платёж 49.99 / demo-merchant / профиль «Обычный» → «Оплатить» | Сообщение «успешно», статус COMPLETED, баланс уменьшился. |
| 4 | 2 мин | Платёж с профилем «Демо: подозрительный профиль» | Красное сообщение блокировки, статус **FRAUD_BLOCKED**, баланс не списан. Открыть `MlClient.java` — показать вызов `/predict`. |
| 5 | 2 мин | P2P-перевод `user → mltest@demo.com` | В истории отправителя «Перевод →», у получателя «Перевод ←». Подождать 5–15 с — заполняются колонки Spark. |
| 6 | 2 мин | Выйти, войти `admin@example.com / admin123` → раздел «Админ» | Управление пользователями: правка баланса, «Разблокировать», запуск бенчмарка ML. |
| 7 | 1 мин | В терминале: `docker compose logs antifraud-ml \| tail -n 20`, `docker compose logs antifraud-spark \| tail -n 20` | Обе подсистемы пишут логи, KMeans отрабатывает. |
| 8 | 30 с | `docker compose down` | Стенд останавливается чисто. |

**Резервный план «если стенд не поднялся»:**
- заранее открытые скриншоты (`docs/figures/` или папка `screenshots/` на рабочем столе);
- запасной экран с прогоном тестов `./mvnw test` (или `mvn test`) зелёным;
- запись экрана демо (mp4) на флешке.

---

## 5. Чек-лист накануне защиты

На ноутбуке:

- [ ] Установлены: Docker Desktop, Node 20, JDK 17, Python 3.11, Git, любой IDE (IntelliJ / VS Code).
- [ ] `git clone` финальной ветки.
- [ ] `docker compose build` прошёл без ошибок.
- [ ] `docker compose up -d`, через 1–3 минуты `docker compose ps` показывает healthy.
- [ ] `bash scripts/check-demo.sh` отрабатывает без ошибок.
- [ ] Сброс БД работает: `docker compose down -v && docker compose up -d` → миграции прошли, seed-аккаунты доступны.
- [ ] Открыт браузер с вкладками: `http://localhost:3000` (UI), GitHub репозиторий, страница задания.
- [ ] В IDE заранее открыты: `SecurityConfig.java`, `TransactionService.java`, `streaming_job.py`, `train.py`, `LoginPage.tsx`.
- [ ] Презентация (PDF/PPTX) на ноутбуке и на флешке.
- [ ] Доклад на 7 минут отрепетирован вслух минимум 2 раза.
- [ ] Зарядка ноутбука, переходник (HDMI/VGA/USB-C), запасная флешка с архивом проекта.

В дороге:

- [ ] Зарядка телефона.
- [ ] Распечатанная или цифровая копия задания и руководства.
- [ ] Бутылка воды.

---

## 6. Ключевые цифры наизусть

| Параметр | Значение |
|---|---|
| Объём датасета | ~20 000 транзакций, ~5% фрод |
| Время инференса ML | 1–5 мс на транзакцию |
| Задержка Spark-контура | 5–15 секунд |
| Порог заморозки Spark | `APP_SPARK_FREEZE_SCORE_THRESHOLD = 0.9` (см. `application.yml`) |
| Срок жизни JWT | 24 часа (`expiration-ms: 86400000`) |
| Политика пароля | ≥8 символов, ≥1 цифра, ≥1 спецсимвол |
| Блокировка после неудачных входов | 5 попыток → блок на 15 минут |
| Эмуляция банка | задержка 20–120 мс, отказ 2% |
| Порты | 3000 (UI), 8088 (API на хосте) / 8080 (внутри контейнера), 8001 (ML), 5432 (Postgres), 6379 (Redis) |
| Seed-аккаунты | `user@example.com / password`, `mltest@demo.com / password`, `admin@example.com / admin123` |

---

## 7. Самопроверка: 10 быстрых вопросов

Однострочные «маркеры» — полные развёрнутые ответы держим в [DEFENSE_QA.md](DEFENSE_QA.md). Если на какой-то не отвечается за 10 секунд — открываем DEFENSE_QA.md.

1. **Почему две подсистемы антифрода, а не одна?** Синхронный ML быстро отсекает очевидное, асинхронный Spark находит распределённые во времени схемы; одна модель не может одновременно дать миллисекундный ответ и глобальный контекст.
2. **Почему K-Means, а не Isolation Forest или DBSCAN?** K-Means естественно ложится на распределённую модель Spark MLlib (линейная масштабируемость), а аномалии трактуются как большое евклидово расстояние до центроида.
3. **Что произойдёт, если ML-сервис упадёт?** Backend получает ошибку HTTP-клиента, транзакция блокируется как невалидируемая (fail-safe), пользователь видит сообщение об ошибке антифрода. Сценарий «fail-open» намеренно не используется.
4. **Почему Redis для идемпотентности, а не БД?** Redis — O(1) и горизонтально масштабируем; идемпотентность по `Idempotency-Key` не должна нагружать транзакционную БД и блокировать платежи.
5. **Как защищены пароли в БД?** BCrypt (Spring Security `PasswordEncoder`), сырые пароли в БД не хранятся, политика валидации на этапе регистрации.
6. **Что мешает обойти ML-блокировку через повторный запрос?** `IdempotencyFilter` фиксирует ответ по `Idempotency-Key` в Redis на 24 часа; повтор вернёт прежний `FRAUD_BLOCKED`.
7. **Как Spark может «заморозить» счёт?** `streaming_job.py` после KMeans вычисляет `spark_score` и при превышении `APP_SPARK_FREEZE_SCORE_THRESHOLD = 0.9` выставляет `fraud_frozen=true` через `psycopg2`; backend читает флаг и блокирует операции.
8. **Какие меры ИБ удовлетворяют требованиям ФСТЭК?** JWT + Spring Security, политика пароля и блокировка перебора (ИАФ), append-only аудит (РСБ), rate limiting (ЗИС), SBOM в CI (УКФ).
9. **Чем ваш шлюз лучше Stripe Radar / ЮKassa?** Stripe Radar — трансграничная передача данных (несоответствие 152-ФЗ); ЮKassa — «чёрный ящик» с фиксированными порогами; in-house даёт полный контроль над метриками и моделью.
10. **Что бы вы улучшили дальше?** Замена синхронной модели на XGBoost (показал лучший F1 в офлайне), потоковый Kafka вместо периодического JDBC-чтения, отдельный сервис аутентификации, графовая модель для P2P-цепочек.

---

## 8. Команды для пуша в новую ветку

Текущая ветка — `cursor-updates`. Цель — создать финальную ветку `defense-final` (или другое имя) и запушить туда состояние проекта к защите.

```bash
cd /home/user2204/Diplom

# 1) Убедиться, что .gitignore обновлён и target/node_modules не попадают
git status

# 2) Добавить обновлённый .gitignore и новый Defense_Prep.md
git add .gitignore docs/Defense_Prep.md

# 3) Добавить весь оставшийся проектный код и документацию
git add backend frontend antifraud-ml antifraud-spark experiment scripts
git add docs docker-compose.yml README.md

# 4) Создать единый коммит финальной версии
git commit -m "Финальная версия к защите: P2P, админка, антифрод, документация, gitignore"

# 5) Создать новую ветку от текущего HEAD и запушить
git checkout -b defense-final
git push -u origin defense-final
```

Имя ветки `defense-final` — пример; можно `release/defense-2026`, `final`, любое.

После пуша:
- проверить на GitHub, что ветка появилась и в ней нет `backend/target/`, `frontend/node_modules/`, `.idea/`;
- если хотите — открыть Pull Request `defense-final → main` и слить, чтобы `main` тоже отражал финальное состояние.

Перенос на ноутбук:

```bash
git clone https://github.com/Bekbolot2804/Diplom.git
cd Diplom
git checkout defense-final
docker compose build
docker compose up -d
```

Дальше — по чек-листу из §5.
