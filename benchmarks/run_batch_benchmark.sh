#!/usr/bin/env bash
# Пример массовой генерации транзакций через API (для объёмов 1k / 1M без JMeter).
# Использование: BASE_URL=http://localhost:8088 TOKEN=... ./run_batch_benchmark.sh 10000
set -euo pipefail
N="${1:-1000}"
BASE_URL="${BASE_URL:-http://localhost:8088}"
TOKEN="${TOKEN:?export TOKEN from login JWT}"
for i in $(seq 1 "$N"); do
  curl -sS -o /dev/null -X POST "$BASE_URL/api/transactions" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"amount\": $(awk -v i="$i" 'BEGIN{print 10 + (i % 50)}'), \"merchant\": \"batch-$i\"}" || true
done
echo "Done $N requests"
