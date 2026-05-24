# Kubernetes (пример)

Образы собираются из корня репозитория (`docker compose build` или отдельные `docker build`).

Минимальный порядок:

1. Загрузить образы в registry кластера.
2. Создать Secret с паролем БД и `APP_JWT_SECRET`.
3. Применить манифесты PostgreSQL (StatefulSet) или использовать управляемый Postgres.
4. Задеплоить `backend`, `frontend`, `antifraud-ml`, Spark (оператор Spark / spark-submit Job).

Пример одного Deployment для backend (замените image и переменные):

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: gateway-backend
spec:
  replicas: 2
  selector:
    matchLabels:
      app: gateway-backend
  template:
    metadata:
      labels:
        app: gateway-backend
    spec:
      containers:
        - name: backend
          image: your-registry/payment-gateway-backend:1.0.0
          ports:
            - containerPort: 8080
          env:
            - name: SPRING_DATASOURCE_URL
              value: jdbc:postgresql://postgres:5432/gateway
            - name: APP_ML_SERVICE_URL
              value: http://antifraud-ml:8000
```

Для HPA: `kubectl autoscale deployment gateway-backend --cpu-percent=70 --min=2 --max=10`.
