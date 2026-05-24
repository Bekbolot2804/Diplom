FROM apache/spark:3.5.1-java17-python3

USER root

# sklearn больше не нужен — кластеризация через Spark MLlib (pyspark.ml)
RUN pip install --no-cache-dir psycopg2-binary

COPY streaming_job.py /app/streaming_job.py
COPY submit.sh /app/submit.sh
RUN chmod +x /app/submit.sh && chown -R spark:spark /app

USER spark
WORKDIR /app
