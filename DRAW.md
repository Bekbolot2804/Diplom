# Схема архитектуры для diagrams.net (draw.io)

Документ содержит **два способа** получить готовую схему микросервисов платежного шлюза.

---

## Способ 1. Вставка Mermaid (быстро)

1. Откройте [https://app.diagrams.net](https://app.diagrams.net) (или десктопный draw.io).
2. Меню: **Arrange → Insert → Advanced → Mermaid…** (в некоторых версиях: **+** слева → **Advanced → Mermaid**).
3. Вставьте блок ниже целиком и нажмите **Insert**.

```mermaid
flowchart LR
  subgraph client["Клиент"]
    U["Браузер"]
  end
  subgraph fe["Frontend"]
    NG["nginx\nReact SPA"]
  end
  subgraph be["Backend"]
    SB["Spring Boot\nREST API"]
  end
  subgraph data["Данные"]
    PG[("PostgreSQL")]
  end
  subgraph ml["ML-антифрод"]
    FA["FastAPI\njoblib-модель"]
  end
  subgraph bd["Big Data-антифрод"]
    SP["PySpark\nMLlib KMeans"]
  end

  U -->|"HTTPS / HTTP"| NG
  NG -->|"/api/* proxy"| SB
  SB -->|"JPA / JDBC"| PG
  SB -->|"HTTP\n/predict"| FA
  SP -->|"JDBC read"| PG
  SP -->|"psycopg2\nUPDATE"| PG
```

После вставки при необходимости: **Arrange → Layout → Horizontal Flow** или вручную раздвиньте блоки, затем **File → Export as → PNG/PDF**.

---

## Способ 2. Импорт XML (полный файл draw.io)

Ниже — содержимое нативного формата **`.drawio`**. Его **нельзя** вставить в диалог Mermaid; нужно сохранить как файл и открыть в draw.io.

### Как использовать

1. Скопируйте **весь** XML из блока «Начало XML» … «Конец XML» (включая строки `<mxfile` … `</mxfile>`).
2. Сохраните в файл, например `gateway-architecture.drawio` (расширение `.drawio`).
3. В draw.io: **File → Open from → Device…** и выберите этот файл.
4. При необходимости отредактируйте подписи стрелок и цвета.

### Начало XML

```xml
<mxfile host="app.diagrams.net" modified="2026-05-11T12:00:00.000Z" agent="Diplom-DRAW.md" version="22.1.0" type="device">
  <diagram id="arch-gateway" name="Архитектура">
    <mxGraphModel dx="1200" dy="800" grid="1" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="1169" pageHeight="827" math="0" shadow="0">
      <root>
        <mxCell id="0"/>
        <mxCell id="1" parent="0"/>

        <mxCell id="t1" value="Рисунок — Архитектура микросервисов платежного шлюза" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontStyle=1;fontSize=14;" vertex="1" parent="1">
          <mxGeometry x="200" y="20" width="500" height="30" as="geometry"/>
        </mxCell>

        <mxCell id="u1" value="Пользователь&#xa;(браузер)" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#fff2cc;strokeColor=#d6b656;" vertex="1" parent="1">
          <mxGeometry x="40" y="200" width="120" height="70" as="geometry"/>
        </mxCell>

        <mxCell id="f1" value="Frontend&#xa;nginx + React" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#dae8fc;strokeColor=#6c8ebf;" vertex="1" parent="1">
          <mxGeometry x="220" y="200" width="130" height="70" as="geometry"/>
        </mxCell>

        <mxCell id="b1" value="Backend&#xa;Java / Spring Boot" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#d5e8d4;strokeColor=#82b366;" vertex="1" parent="1">
          <mxGeometry x="420" y="200" width="140" height="70" as="geometry"/>
        </mxCell>

        <mxCell id="p1" value="PostgreSQL&#xa;(транзакции, аудит)" style="shape=cylinder3;whiteSpace=wrap;html=1;boundedLbl=1;backgroundOutline=1;size=12;fillColor=#e1d5e7;strokeColor=#9673a6;" vertex="1" parent="1">
          <mxGeometry x="640" y="180" width="100" height="90" as="geometry"/>
        </mxCell>

        <mxCell id="m1" value="ML-антифрод&#xa;Python / FastAPI" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#f8cecc;strokeColor=#b85450;" vertex="1" parent="1">
          <mxGeometry x="420" y="360" width="140" height="70" as="geometry"/>
        </mxCell>

        <mxCell id="s1" value="Big Data-антифрод&#xa;Spark + MLlib KMeans" style="rounded=1;whiteSpace=wrap;html=1;fillColor=#ffe6cc;strokeColor=#d79b00;" vertex="1" parent="1">
          <mxGeometry x="610" y="360" width="160" height="70" as="geometry"/>
        </mxCell>

        <mxCell id="e1" style="endArrow=classic;html=1;rounded=0;" edge="1" parent="1" source="u1" target="f1">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>
        <mxCell id="e1l" value="HTTPS/HTTP" style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];" vertex="1" connectable="0" parent="e1">
          <mxGeometry x="-0.1" y="1" relative="1" as="geometry"><mxPoint as="offset"/></mxGeometry>
        </mxCell>

        <mxCell id="e2" style="endArrow=classic;html=1;rounded=0;" edge="1" parent="1" source="f1" target="b1">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>
        <mxCell id="e2l" value="proxy /api" style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];" vertex="1" connectable="0" parent="e2">
          <mxGeometry x="-0.1" y="1" relative="1" as="geometry"><mxPoint as="offset"/></mxGeometry>
        </mxCell>

        <mxCell id="e3" style="endArrow=classic;html=1;rounded=0;" edge="1" parent="1" source="b1" target="p1">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>
        <mxCell id="e3l" value="JPA / JDBC" style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];" vertex="1" connectable="0" parent="e3">
          <mxGeometry x="-0.1" y="1" relative="1" as="geometry"><mxPoint as="offset"/></mxGeometry>
        </mxCell>

        <mxCell id="e4" style="endArrow=classic;html=1;rounded=0;exitX=0.5;exitY=1;entryX=0.5;entryY=0;" edge="1" parent="1" source="b1" target="m1">
          <mxGeometry relative="1" as="geometry"/>
        </mxCell>
        <mxCell id="e4l" value="HTTP /predict" style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];" vertex="1" connectable="0" parent="e4">
          <mxGeometry x="-0.2" y="2" relative="1" as="geometry"><mxPoint as="offset"/></mxGeometry>
        </mxCell>

        <mxCell id="e5" style="endArrow=classic;html=1;rounded=0;exitX=1;exitY=0.5;entryX=0;entryY=0.75;" edge="1" parent="1" source="s1" target="p1">
          <mxGeometry relative="1" as="geometry"><Array as="points"><mxPoint x="600" y="320"/><mxPoint x="600" y="268"/></Array></mxGeometry>
        </mxCell>
        <mxCell id="e5l" value="JDBC + UPDATE" style="edgeLabel;html=1;align=center;verticalAlign=middle;resizable=0;points=[];" vertex="1" connectable="0" parent="e5">
          <mxGeometry x="-0.15" y="-1" relative="1" as="geometry"><mxPoint as="offset"/></mxGeometry>
        </mxCell>

      </root>
    </mxGraphModel>
  </diagram>
</mxfile>
```

### Конец XML

---

## Подпись для отчёта (ГОСТ)

**Рисунок 1** — Архитектурная схема взаимодействия микросервисов платежного шлюза

*(Номер рисунка уточняется по оглавлению вашего НИР/ВКР.)*

---

## Примечание

Соответствие схемы коду и `docker-compose.yml`: сервисы `frontend`, `backend`, `postgres`, `antifraud-ml`, кластер Spark и задание `antifraud-spark-job`. Профиль TLS (`frontend-tls`) в схеме обобщён как «HTTPS/HTTP» на стороне клиента — при необходимости добавьте отдельную подпись «TLS termination (nginx)».
