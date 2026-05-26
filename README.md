# Платежный шлюз с антифродом (ML + Spark)

**Техническое задание:** [docs/TZ.md](docs/TZ.md) (детальное). **ТЗ (формат кафедры):** [docs/TZ_GOST.md](docs/TZ_GOST.md). **Задание на ВКР (актуальное):** [docs/Zadanie_VKR_2025.md](docs/Zadanie_VKR_2025.md). **Руководство пользователя:** [docs/User_Guide.md](docs/User_Guide.md).

Монорепозиторий: Spring Boot (API), React (UI), Python FastAPI (ML), PySpark (Big Data), PostgreSQL, Docker Compose.

## Требования

- Docker и Docker Compose v2
- (опционально) Java 17, Node 20, Python 3.11 — для локальной разработки без контейнеров

## Перенос на другой компьютер (ноутбук)

- **Git:** `git clone <URL>` → `docker compose build` → `docker compose up -d`
- **Архив:** `./scripts/pack-for-transfer.sh` на ПК → скопировать `diplom-project.tar.gz` → распаковать на ноутбуке

Подробно: **[docs/DEMO_AND_TRANSFER.md](docs/DEMO_AND_TRANSFER.md)** (демо Frontend / Backend / ML / Spark, чеклист).

Перед показом: `./scripts/check-demo.sh`

## Быстрый старт

```bash
cd Diplom
docker compose build
docker compose up -d
```

При первом запуске контейнер `antifraud-ml` сначала обучает модель (1–3 мин), затем поднимает API.

| Сервис        | URL |
|---------------|-----|
| Frontend      | http://localhost:3000 |
| Backend API   | http://localhost:8088 (порт задаётся переменной `BACKEND_HTTP_PORT`, по умолчанию **8088**, чтобы не конфликтовать с занятым 8080) |
| ML API        | http://localhost:8001 |
| Prometheus    | http://localhost:9090 (профиль `observability`) |
| Grafana       | http://localhost:3001 (admin/admin, профиль `observability`) |

### Учётные записи по умолчанию

- Пользователь: `user@example.com` / `password`
- Администратор: `admin@example.com` / `admin123`

Создаются миграцией Flyway (`V2__seed.sql`).

## Порт 8080 занят на машине

Если нужен именно **8080** снаружи: в каталоге проекта создайте файл `.env` со строкой `BACKEND_HTTP_PORT=8080` либо один раз выполните `BACKEND_HTTP_PORT=8080 docker compose up -d`. Освободить порт можно так (WSL/Linux): `sudo ss -tlnp | grep ':8080'` или `sudo lsof -i :8080`.

## Переменные окружения (backend)

См. `docker-compose.yml`. Основные:

- `SPRING_DATASOURCE_URL` — JDBC PostgreSQL
- `APP_ML_SERVICE_URL` — URL FastAPI ML
- `APP_JWT_SECRET` — секрет JWT (в проде задать свой)

## Датасет для обучения ML

По умолчанию при старте контейнера `antifraud-ml` генерируется синтетический датасет (аналог признаков `creditcard.csv`) и обучаются логистическая регрессия, Random Forest, XGBoost и MLP; для инференса используется лучшая по F1 модель.

Чтобы использовать файл [Kaggle Credit Card Fraud Detection](https://www.kaggle.com/datasets/mlg-ulb/creditcardfraud), смонтируйте CSV в контейнер и задайте `TRAIN_DATA_PATH=/data/creditcard.csv`.

## Нагрузочное тестирование

- Админ-панель: прогон ML на N вызовов с метриками latency/TPS.
- Скрипт: [`benchmarks/run_batch_benchmark.sh`](benchmarks/run_batch_benchmark.sh) (нужен JWT в `TOKEN`).
- JMeter: `docker compose --profile benchmarks run --rm jmeter -n -t /tests/payment-gateway.jmx` (задайте переменную `token` в JMX или UI).
- Профиль **Kafka** (инфраструктура для расширения): `docker compose --profile kafka up -d`.
- Мониторинг: `docker compose --profile observability up -d` (Prometheus + Grafana).
- Мутационное тестирование Java: `mvn pitest:mutationCoverage` в каталоге `backend`.

## Документация для НИР

- [docs/NIR_PROJECT_DESCRIPTION.md](docs/NIR_PROJECT_DESCRIPTION.md) — архитектура, сравнение ML vs Spark, датасеты
- [docs/DEMO_AND_TRANSFER.md](docs/DEMO_AND_TRANSFER.md) — перенос и демонстрация
- [DRAW.md](DRAW.md) — схема для draw.io

## Структура

- `backend/` — Spring Boot, JWT, интеграция ML и запись транзакций для Spark
- `scripts/` — `pack-for-transfer.sh`, `check-demo.sh`
- `frontend/` — React + Vite + TypeScript
- `antifraud-ml/` — FastAPI, scikit-learn, XGBoost
- `antifraud-spark/` — PySpark (микробатчи JDBC + KMeans + аномалии по сумме)
- `benchmarks/` — JMeter-план и скрипты
- `.github/workflows/ci.yml` — CI (сборка и тесты)

## Лицензия

Учебный проект.
