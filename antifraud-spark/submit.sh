#!/bin/bash
set -e
MASTER="${SPARK_MASTER_URL:-local[*]}"
echo "Submitting to $MASTER"
exec /opt/spark/bin/spark-submit \
  --master "$MASTER" \
  --packages org.postgresql:postgresql:42.7.3 \
  /app/streaming_job.py
