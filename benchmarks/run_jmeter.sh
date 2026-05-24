#!/usr/bin/env bash
# Запуск нагрузочного JMeter-сценария в CLI-режиме.
# Использование:
#   ./run_jmeter.sh                    # 10 потоков, 5 итераций, хост localhost:8088
#   THREADS=50 LOOPS=20 ./run_jmeter.sh
#   HOST=10.0.0.1 PORT=8080 ./run_jmeter.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
JMX="$SCRIPT_DIR/payment-gateway.jmx"
RESULTS_DIR="$SCRIPT_DIR/results"
mkdir -p "$RESULTS_DIR"

HOST="${HOST:-localhost}"
PORT="${PORT:-8088}"
THREADS="${THREADS:-10}"
RAMP_UP="${RAMP_UP:-30}"
LOOPS="${LOOPS:-5}"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
REPORT_DIR="$RESULTS_DIR/report_$TIMESTAMP"

echo "===== JMeter Load Test ====="
echo "Target: http://$HOST:$PORT"
echo "Threads: $THREADS, Ramp-up: ${RAMP_UP}s, Loops: $LOOPS"
echo "Results: $REPORT_DIR"
echo "==========================="

# Поиск jmeter в PATH или в JMETER_HOME
JMETER_BIN="${JMETER_HOME:-}/bin/jmeter"
if ! command -v jmeter &>/dev/null; then
  if [ ! -x "$JMETER_BIN" ]; then
    echo "ERROR: jmeter не найден. Установите Apache JMeter и добавьте в PATH или задайте JMETER_HOME."
    exit 1
  fi
else
  JMETER_BIN=jmeter
fi

$JMETER_BIN -n \
  -t "$JMX" \
  -l "$RESULTS_DIR/results_$TIMESTAMP.jtl" \
  -e -o "$REPORT_DIR" \
  -Jhost="$HOST" \
  -Jport="$PORT" \
  -Jthreads="$THREADS" \
  -Jrampup="$RAMP_UP" \
  -Jloops="$LOOPS"

echo ""
echo "Тест завершён. HTML-отчёт: $REPORT_DIR/index.html"
