# OpenTelemetry Distributed Tracing Demo (Spring Boot 3 + Gradle + PostgreSQL + Jaeger)

This project demonstrates end-to-end OpenTelemetry distributed tracing using the **OpenTelemetry Java Agent** (zero-code auto-instrumentation):

```text
Insomnia ──HTTP──▶ API 1 (:8081) ──HTTP (traceparent)──▶ API 2 (:8082) ──JDBC──▶ PostgreSQL (:5432)
                         │                                     │
                         └────────────── OTLP (:4318) ─────────┴──────────▶ Jaeger UI (:16686)
```

Gradle automatically downloads `opentelemetry-javaagent` from Maven Central and attaches `-javaagent` when you run `bootRun`, so no manual JAR download is required.

## Prerequisites

- **Java 21** (`JAVA_HOME` pointing to JDK 21)
- **Docker** (for PostgreSQL and Jaeger)
- **Insomnia** (or `curl`)

## 1. Start PostgreSQL and Jaeger

```powershell
docker compose up -d
```

This starts:
- **PostgreSQL 16** on `localhost:5432` (database `tracedb`, pre-seeded with `items` from `db/init.sql`)
- **OTel Collector** on `localhost:4318` (receives OTLP traces, forwards to Jaeger, and generates `spanmetrics` histograms for Prometheus)
- **Jaeger UI** on http://localhost:16686 (traces + **Monitor** tab with P50/P75/P95/P99)
- **Prometheus** on http://localhost:9090
- **Grafana** on http://localhost:3000 (opens directly on the **P50 / P90 / P95 / P99** dashboard, no login needed)

## 2. Run API 2 and API 1 locally

Open two terminals in the project root:

**Terminal 1 (API 2 — port 8082):**
```powershell
.\gradlew.bat :api2:bootRun
```

**Terminal 2 (API 1 — port 8081):**
```powershell
.\gradlew.bat :api1:bootRun
```

## 3. Send Requests from Insomnia

- **List all items:** `GET http://localhost:8081/api/items`
- **Get one item:** `GET http://localhost:8081/api/items/1`
- **Create an item:** `POST http://localhost:8081/api/items`
  - Header: `Content-Type: application/json`
  - Body:
    ```json
    {
      "name": "Ergonomic Mouse",
      "category": "Accessories",
      "price": 79.90
    }
    ```

Both `api1` and `api2` return the same `traceId` in the JSON response (and in the `X-Trace-Id` response header), and log the same `trace_id` in their console output.

## 4. Inspect the Trace in Jaeger

1. Open http://localhost:16686
2. Select Service **`api1`** and click **Find Traces** (or paste the `traceId` from Insomnia into the search box).
3. Click a trace to inspect the full waterfall:
   - `api1`: `GET /api/items` (incoming HTTP server span)
   - `api1`: `GET` (outgoing `RestClient` HTTP client span carrying W3C `traceparent`)
   - `api2`: `GET /internal/items` (incoming HTTP server span)
   - `api2`: `SELECT tracedb.items` (PostgreSQL JDBC span with SQL statement & DB attributes)

## Optional: Running from IntelliJ IDEA / VS Code

If you run `Api1Application` or `Api2Application` directly from your IDE instead of `gradlew bootRun`, first copy the agent JAR locally:

```powershell
.\gradlew.bat :api1:copyOtelAgent
```

Then add these VM options to your IDE Run Configuration:
- For **api1**:
  ```text
  -javaagent:build/otel/opentelemetry-javaagent.jar -Dotel.service.name=api1 -Dotel.exporter.otlp.endpoint=http://localhost:4318 -Dotel.exporter.otlp.protocol=http/protobuf -Dotel.metrics.exporter=none -Dotel.logs.exporter=none
  ```
- For **api2**:
  ```text
  -javaagent:build/otel/opentelemetry-javaagent.jar -Dotel.service.name=api2 -Dotel.exporter.otlp.endpoint=http://localhost:4318 -Dotel.exporter.otlp.protocol=http/protobuf -Dotel.metrics.exporter=none -Dotel.logs.exporter=none
  ```

## 5. Load Testing with k6

A k6 script is included at `loadtest/script.js` to generate multiple requests (`GET /api/items`, `GET /api/items/{id}`, and `POST /api/items`) and verify that `traceId` propagates from `api1` to `api2` on every call.

**If k6 is installed locally:**
```powershell
k6 run loadtest/script.js
```

**Or using Docker (no local k6 install needed):**
```powershell
Get-Content loadtest/script.js -Raw | docker run --rm -i -e BASE_URL=http://host.docker.internal:8081 grafana/k6 run -
```

