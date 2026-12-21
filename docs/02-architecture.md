# 02 — System Architecture

## 1. Deployed topology (GCP, us-central1)

```mermaid
flowchart LR
    subgraph Users
        U[Staff browser]
        C[Client system<br/>X-API-Key]
    end

    subgraph Firebase
        FH[Firebase Hosting<br/>Next.js static export]
    end

    subgraph CloudRun[Cloud Run - scale to zero]
        API[ef-api<br/>Spring Boot]
        WK[ef-worker<br/>Spring Boot]
    end

    subgraph Data
        SQL[(Cloud SQL<br/>PostgreSQL 16<br/>db-f1-micro)]
        GCS[(Cloud Storage<br/>invoice files)]
        VM[e2-micro VM<br/>Redis 7 - always free]
    end

    subgraph Messaging
        T1[[Pub/Sub topic<br/>invoice-processing]]
        DLT[[Pub/Sub topic<br/>invoice-processing-dlq]]
    end

    SM[Secret Manager]
    LOG[Cloud Logging<br/>& Monitoring]

    U --> FH
    FH -- REST + JWT --> API
    C -- REST + API key --> API
    API --> SQL
    API --> GCS
    API --> VM
    API -- outbox relay publishes --> T1
    T1 -- push subscription<br/>exp. backoff --> WK
    T1 -- after max deliveries --> DLT
    DLT -- push --> WK
    WK --> SQL
    WK --> GCS
    API -.-> SM
    WK -.-> SM
    API -.-> LOG
    WK -.-> LOG
```

## 2. Local topology (Docker Compose)

Identical code, different Spring profile (`local`):

| Concern | Local | Prod |
|---|---|---|
| Database | `postgres:16` container | Cloud SQL |
| Cache / rate limit | `redis:7` container | Redis on e2-micro VM |
| Messaging | `apache/kafka` (KRaft, single node) + Kafka UI | Pub/Sub |
| Files | `./data/uploads` volume | Cloud Storage |
| Secrets | `.env` file | Secret Manager |

## 3. Module layout (hexagonal)

```mermaid
flowchart TB
    subgraph ef-core
        D[domain<br/>entities, value objects, statuses]
        P[ports<br/>EventPublisher, FileStorage,<br/>NotificationSender, Clock]
        S[application services<br/>Ingestion, Validation, Workflow,<br/>Processing, Retry, Reporting]
        R[persistence<br/>JPA repositories, Flyway]
        X[transform<br/>Json/Xml/Csv mappers]
    end
    subgraph adapters
        PS[messaging-pubsub]
        KF[messaging-kafka]
        ST[storage-gcs / storage-local]
    end
    subgraph ef-api
        W[REST controllers, DTOs,<br/>security filters, outbox relay]
    end
    subgraph ef-worker
        H[event endpoint / Kafka listener<br/>-> ProcessingService]
    end
    W --> S
    H --> S
    S --> P
    S --> R
    S --> X
    PS -. implements .-> P
    KF -. implements .-> P
    ST -. implements .-> P
```

Rule: `ef-core` has **no** dependency on Spring Web, Pub/Sub or Kafka libraries. Adapters depend on core, never the reverse. ArchUnit tests enforce this.

## 4. Invoice processing sequence

```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant API as ef-api
    participant DB as PostgreSQL
    participant Relay as Outbox relay
    participant Bus as Pub/Sub or Kafka
    participant Worker as ef-worker

    Client->>API: POST /api/v1/invoices (X-API-Key, Idempotency-Key)
    API->>API: auth, rate limit, schema validation
    API->>DB: BEGIN; insert invoice, transaction(PENDING), outbox row; COMMIT
    API-->>Client: 202 Accepted {transactionId, correlationId}
    loop every 2s (or on commit hook)
        Relay->>DB: SELECT ... FROM outbox WHERE published=false FOR UPDATE SKIP LOCKED
        Relay->>Bus: publish TransactionSubmitted
        Relay->>DB: mark published
    end
    Bus->>Worker: deliver message
    Worker->>DB: UPDATE transaction SET status=PROCESSING WHERE id=? AND status IN (PENDING, RETRY_SCHEDULED) AND version=?
    alt row updated (first delivery)
        Worker->>Worker: run validation + workflow rules
        Worker->>DB: save results, events, status SUCCESSFUL/FAILED
        Worker-->>Bus: ack (HTTP 2xx / commit offset)
    else 0 rows (duplicate delivery)
        Worker-->>Bus: ack, no-op
    else transient error
        Worker->>DB: retry_attempts++, status RETRY_SCHEDULED, nextAttemptAt
        Worker-->>Bus: nack (HTTP 5xx / no commit) → redelivery with backoff
    end
    Note over Bus,Worker: After maxDeliveryAttempts the broker routes to the DLQ topic;<br/>the DLQ handler marks the transaction DEAD_LETTER.
```

## 5. Retry model

| Failure type | Examples | Handling |
|---|---|---|
| Business failure (permanent) | validation error, amount over threshold, unknown supplier | status `FAILED`, no retry, visible in Failed Transactions |
| Transient | DB timeout, lock conflict, storage 503 | status `RETRY_SCHEDULED`, backoff `min(2s × 2^n, 5 min) ± 20 % jitter`, up to `maxRetries` |
| Exhausted | transient failure after `maxRetries` | `DEAD_LETTER`, reason recorded |
| Manual | operator clicks Retry | new `retry_attempts` row (trigger=MANUAL), status back to `PENDING`, new outbox event |

Pub/Sub subscription is configured with `minimumBackoff=10s`, `maximumBackoff=600s`, `maxDeliveryAttempts=5` and a dead-letter topic. Kafka adapter uses Spring Kafka `DefaultErrorHandler` with `ExponentialBackOffWithMaxRetries` and a `DeadLetterPublishingRecoverer` to `invoice-processing.DLT`. Both produce the same DB-visible behaviour.

## 6. Security architecture

- **Filter chain 1** (`/api/v1/ingest/**`-style client routes: `POST /invoices*`, `GET /invoices*` when called with `X-API-Key`): `ApiKeyAuthenticationFilter` → looks up key by prefix (Redis-cached), verifies hash, checks client permissions and limits → `RateLimitFilter`.
- **Filter chain 2** (dashboard routes): `JwtAuthenticationFilter` → stateless, `@PreAuthorize` role checks.
- `/api/v1/auth/**`, `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**` are public; auth endpoints are IP rate-limited.
- Worker push endpoint accepts only Pub/Sub OIDC-signed requests (Cloud Run IAM `roles/run.invoker` for the Pub/Sub service account; service is not publicly invokable).

## 7. Observability

- JSON logs (Logback + logstash encoder) → Cloud Logging picks them up automatically on Cloud Run.
- MDC: `correlationId`, `transactionId`, `clientId`, `userId`.
- Micrometer metrics: `ef.invoices.submitted`, `ef.transactions.processed{status}`, `ef.processing.duration`, `ef.retries`, `ef.dlq.size`. Exposed via `/actuator/prometheus` locally; Cloud Monitoring uses log-based metrics in prod (free).
- System Health page reads `/actuator/health` (DB, Redis, broker, storage indicators) plus queue depth from the DB.
