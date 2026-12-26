# Requirements Checklist

Legend: ✅ done and verified · 🟡 written, awaiting a build/test run · ⬜ pending.

**Verification note:** the Java code was written in an environment without access to Maven Central, so it
has not yet been compiled or tested there. The first `docker compose up --build` / `mvn verify` on Joseph's
machine (or in GitHub Actions) is the first real compile. Items move from 🟡 to ✅ once that run is green.
The frontend was built successfully (`npm run build`, type-checked) for every page.

## Phase 0 — Planning
| Item | Status | Evidence |
|---|---|---|
| Requirements, architecture, ER diagram, API contracts, structure, milestones, cost estimate | ✅ | `docs/01`–`07` |
| Scaffold builds | ✅ | Joseph ran `mvn verify` → BUILD SUCCESS (22 Dec 2026) |

## Modules
| Area | IDs | Status | Where |
|---|---|---|---|
| A. Auth & users | AUTH-1…8 | 🟡 | `core/auth`, `api/web/auth`, `api/security`; tests: `AuthServiceTest`, `RefreshTokenServiceTest`, `PasswordPolicyTest`, `JwtServiceTest` |
| B. Clients & API keys, limits, usage | CLIENT-1…5 | 🟡 | `core/client`, `api/web/client`, `ApiKeyAuthenticationFilter` |
| C. Ingestion JSON / XML / CSV, idempotency, correlation IDs, file checks | INGEST-1…8 | 🟡 | `core/ingestion`, `api/web/invoice`; tests: `XmlInvoiceReaderTest` (incl. XXE), `CsvInvoiceReaderTest` |
| D. Validation engine (configurable, field-level) | VAL-1…5 | 🟡 | `core/validation`; test: `ValidationEngineTest` |
| E. Transformation (3 inputs, JSON + XML output) | XFORM-1…2 | 🟡 | `core/transform`, `GET /invoices/{id}?format=xml` |
| F. Workflows (5 rules, versions, activate) | WF-1…4 | 🟡 | `core/workflow` |
| G. Async processing (outbox, Kafka, Pub/Sub adapter) | ASYNC-1…4 | 🟡 | `core/outbox`, `core/processing`, `api/messaging`, `worker/*` |
| H. Transaction monitoring | TXN-1…3 | 🟡 | `TransactionQueryService` |
| I. Retries, backoff, DLQ, manual retry, reprocess | RETRY-1…6 | 🟡 | `ProcessingService`, `RetryService`, `KafkaConsumerConfig`; test: `RetryPolicyTest` |
| J. Audit, rate limiting, CORS, OWASP measures | SEC-1…6 | 🟡 | `core/audit`, `RateLimiter`, `GlobalExceptionHandler`; test: `ReportServiceCsvTest` (CSV injection) |
| K. Analytics, CSV export | REPORT-1…3 | 🟡 | `core/reporting`, `api/web/report` |
| Frontend: 18 required pages (+ profile, validation rules, auth pages) | — | ✅ build | `frontend/src/app` |
| Flyway migrations, all tables | — | 🟡 | `V1`–`V4` |
| Demo admin, sample data, scenarios | — | 🟡 | `DemoAdminBootstrap`, `samples/` |
| Integration tests (Testcontainers: Postgres, Kafka end-to-end) | — | ⬜ | to add once the build is green |
| Performance results (k6) | NFR-1, NFR-2 | ⬜ | script ready: `infra/k6/submit-invoices.js`; no numbers until measured |
| GCP deployment, Cloud Build, billing alerts, teardown script | §7, §8 | ⬜ | planned in `docs/07-gcp-cost-estimate.md` |
| Screenshots, demo video | §10 | ⬜ | after deployment |
