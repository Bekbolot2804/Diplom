#!/usr/bin/env bash
# Упаковка проекта для переноса на другой ПК (USB, облако) без тяжёлых артефактов.
# Использование: из корня репозитория: ./scripts/pack-for-transfer.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${ROOT}/diplom-project.tar.gz"

cd "$(dirname "$ROOT")"
PROJECT_NAME="$(basename "$ROOT")"

echo "Упаковка: $PROJECT_NAME -> $OUT"
tar --exclude="${PROJECT_NAME}/frontend/node_modules" \
    --exclude="${PROJECT_NAME}/backend/target" \
    --exclude="${PROJECT_NAME}/.git" \
    --exclude="${PROJECT_NAME}/diplom-project.tar.gz" \
    --exclude="${PROJECT_NAME}/benchmarks/results" \
    --exclude="${PROJECT_NAME}/tls/nginx-selfsigned.key" \
    -czvf "$OUT" "$PROJECT_NAME"

echo ""
echo "Готово: $OUT"
echo "На ноутбуке: tar -xzvf diplom-project.tar.gz && cd $PROJECT_NAME && docker compose build && docker compose up -d"
