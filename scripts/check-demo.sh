#!/usr/bin/env bash
# Быстрая проверка перед демонстрацией на ноутбуке.
set -euo pipefail

BACKEND_PORT="${BACKEND_HTTP_PORT:-8088}"
BASE_BACKEND="http://localhost:${BACKEND_PORT}"
ML="http://localhost:8001"
SPARK_UI="http://localhost:8082"
FRONTEND="http://localhost:3000"

ok=0
fail=0

check() {
  local name="$1"
  local cmd="$2"
  if eval "$cmd" >/dev/null 2>&1; then
    echo "[OK]   $name"
    ok=$((ok + 1))
  else
    echo "[FAIL] $name"
    fail=$((fail + 1))
  fi
}

echo "=== Проверка демо (Backend :${BACKEND_PORT}) ==="
check "Frontend :3000" "curl -sf -o /dev/null $FRONTEND"
check "Backend health" "curl -sf $BASE_BACKEND/actuator/health | grep -q UP"
check "ML health + model" "curl -sf $ML/health | grep -q model_loaded"
check "Spark UI :8082" "curl -sf -o /dev/null $SPARK_UI"

echo ""
echo "Контейнеры:"
docker compose ps 2>/dev/null || echo "(запустите из каталога Diplom: docker compose up -d)"

echo ""
if [ "$fail" -eq 0 ]; then
  echo "Готово к демо: $ok проверок пройдено."
  echo "UI: $FRONTEND  login: user@example.com / password"
  exit 0
else
  echo "Не готово: $fail ошибок. См. docs/DEMO_AND_TRANSFER.md"
  exit 1
fi
