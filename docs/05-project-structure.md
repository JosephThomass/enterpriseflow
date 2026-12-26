# 05 — Project Structure

```
enterpriseflow/
├── backend/                         Maven multi-module (Java 17, Spring Boot 3.x)
│   ├── pom.xml                      parent: dependency management, plugins, JaCoCo, ArchUnit
│   ├── ef-core/                     domain + application services + persistence (no web, no broker SDKs)
│   │   └── src/main/java/dev/enterpriseflow/core/
│   │       ├── common/              ids, clock, errors, pagination, correlation context
│   │       ├── auth/                User, Role, RefreshToken, services
│   │       ├── client/              BusinessClient, ApiCredential, key hashing, usage
│   │       ├── invoice/             Invoice, InvoiceItem, NormalizedInvoice
│   │       ├── transform/           JsonInvoiceMapper, XmlInvoiceMapper, CsvInvoiceMapper, writers
│   │       ├── validation/          ValidationEngine, rules/*, ValidationResult
│   │       ├── workflow/            Workflow, WorkflowVersion, BusinessRule strategies
│   │       ├── transaction/         Transaction, TransactionEvent, status machine
│   │       ├── processing/          ProcessingService, RetryPolicy, failure classifier
│   │       ├── outbox/              OutboxEvent, OutboxRelay (port-driven)
│   │       ├── audit/               AuditLog, AuditService
│   │       ├── reporting/           ReportQueryService (native SQL aggregates)
│   │       └── port/                TransactionEventPublisher, FileStorage, NotificationSender
│   │   └── src/main/resources/db/migration/   V1__baseline.sql, V2__..., R__seed_roles.sql
│   ├── ef-api/                      Spring Boot app #1
│   │   └── src/main/java/dev/enterpriseflow/api/
│   │       ├── config/              Security (2 chains), CORS, OpenAPI, Jackson, Redis
│   │       ├── security/            JwtService, JwtFilter, ApiKeyFilter, RateLimitFilter
│   │       ├── web/                 controllers per module, DTOs, mappers (MapStruct)
│   │       └── error/               GlobalExceptionHandler (ProblemDetail)
│   └── ef-worker/                   Spring Boot app #2
│       └── src/main/java/dev/enterpriseflow/worker/
│           ├── pubsub/              push endpoint (profile pubsub)
│           ├── kafka/               listener wiring (profile kafka)
│           └── scheduler/           retry scheduler
├── frontend/                        Next.js 15, TypeScript, Tailwind, Recharts, static export
│   ├── src/app/(auth)/login, register, reset-password
│   ├── src/app/(dashboard)/         dashboard, invoices, invoices/new, invoices/bulk,
│   │                                transactions, transactions/[id], failed, retries,
│   │                                dead-letter, workflows, workflows/new, workflows/[id],
│   │                                clients, clients/[id]/api-keys, users, audit, reports, health
│   ├── src/components/              layout (Sidebar, Topbar), DataTable, StatusBadge, charts
│   └── src/lib/                     api client (typed from OpenAPI), auth store, hooks
├── infra/
│   ├── docker/                      Dockerfile.api, Dockerfile.worker (layered, distroless)
│   ├── gcp/                         setup.sh (approval-gated), pubsub.sh, teardown.sh, kill-switch.md
│   └── k6/                          load test scripts
├── samples/                         valid/invalid/duplicate invoices: JSON, XML, CSV; Postman collection
├── docs/                            this folder; screenshots/, adr/
├── .github/workflows/               ci.yml (build, test, Testcontainers, coverage, dependency-check),
│                                    deploy.yml (manual, builds images → Cloud Build deploy)
├── cloudbuild.yaml                  deploy step for Cloud Run
├── docker-compose.yml               postgres, redis, kafka, kafka-ui, api, worker, frontend
├── .env.example
└── README.md
```

Note: the messaging and storage adapters live inside the app that uses them (publishers in `ef-api/messaging`, consumers in `ef-worker/kafka` and `ef-worker/pubsub`, local file storage in `ef-core/storage`) rather than in separate Maven modules; `ef-core` still has no broker dependency.

Package naming: `dev.enterpriseflow.*`. One controller per resource; services are interfaces + `Default*` implementations only where more than one implementation is realistic (ports), otherwise plain classes.
