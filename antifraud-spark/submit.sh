#!/bin/bash
set -e
MASTER="${SPARK_MASTER_URL:-local[*]}"
echo "Submitting to $MASTER"
exec /opt/spark/bin/spark-submit \
  --master "$MASTER" \
  /app/streaming_job.py
