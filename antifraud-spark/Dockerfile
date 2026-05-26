FROM apache/spark:3.5.1-java17-python3

USER root

# sklearn больше не нужен — кластеризация через Spark MLlib (pyspark.ml)
RUN pip install --no-cache-dir psycopg2-binary numpy

# JDBC для spark.read.format("jdbc") — без runtime --packages / Ivy
RUN curl -fsSL -o /opt/spark/jars/postgresql-42.7.3.jar \
  https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.3/postgresql-42.7.3.jar

RUN mkdir -p /home/spark/.ivy2/cache /home/spark/.ivy2/jars \
    && chown -R spark:spark /home/spark/.ivy2

COPY streaming_job.py /app/streaming_job.py
COPY submit.sh /app/submit.sh
RUN chmod +x /app/submit.sh && chown -R spark:spark /app

USER spark
WORKDIR /app
