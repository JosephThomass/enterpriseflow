# 01 — Finalized Requirements

Status: **Phase 0 — frozen for v1.0** (changes after this point go through the change log at the bottom).

This document turns the original project brief into testable requirements. Each requirement has an ID that the checklist (`docs/CHECKLIST.md`), tests and commits refer to.

## 1. Scope decisions

These are the places where the brief leaves room for interpretation. Each decision is recorded so it can be defended in an interview.

| # | Decision | Reason |
|---|----------|--------|
| D1 | **Two deployable Spring Boot services**: `ef-api` (HTTP) and `ef-worker` (event consumer), sharing a `ef-core` module. | Brief asks for a separate worker "if required". Splitting lets the API scale to zero independently and shows real event-driven design. |
| D2 | **Messaging port** `TransactionEventPublisher` / `TransactionEventHandler` with two adapters: `pubsub` (GCP, deployed) and `kafka` (local Docker Compose). Selected by Spring profile. | Brief section 2 and G. Core logic never imports a broker SDK. |
| D3 | In production the worker receives Pub/Sub **push** messages over HTTPS (Cloud Run, scales to zero). Locally it uses a Kafka consumer. | Pull subscribers need an always-on instance (cost). Push + Pub/Sub's own retry policy and dead-letter topic give acknowledgement, backoff and DLQ for free. |
| D4 | Application-level retries are **also** tracked in `retry_attempts`, with exponential backoff computed by the app (`baseDelay * 2^n`, capped, with jitter). Transient vs permanent failures are classified by exception type. | Brief I requires visible retry history and manual retry, which broker-only retries cannot show. |
| D5 | **Transactional outbox** table (`outbox_events`) between "persist transaction" and "publish event". A scheduled relay publishes pending rows. | Prevents the classic lost-event / phantom-event bug when DB commit and publish are not atomic. This is the senior-level detail interviewers look for. |
| D6 | **Idempotency**: (a) `Idempotency-Key` header on submission endpoints, stored per client; (b) unique constraint `(client_id, invoice_number)` on invoices; (c) worker checks transaction status with an optimistic-lock `version` column before processing, so a redelivered message is a no-op. | Brief C, G, I: duplicate prevention during submission and retries. |
| D7 | Redis is used for: rate-limit buckets (Bucket4j), API-key lookup cache, report summary cache. In production Redis runs on the **always-free e2-micro VM**, not Memorystore. If Redis is unavailable the app falls back to in-memory (Caffeine) and logs a warning. | Memorystore Basic 1 GB costs ≈ ₹3,200/month — over budget for a demo. See `07-gcp-cost-estimate.md`. |
| D8 | Uploaded XML/CSV files are stored in **Cloud Storage** (prod) or a local folder (dev) behind a `FileStorage` port. | Brief 7. |
| D9 | Password reset sends the reset link via a `NotificationSender` port. v1 adapter logs the link (dev) / writes it to the audit log and returns it only to ADMIN (demo). No paid email service. | Brief 8 forbids unnecessary external services. Honest about what it does. |
| D10 | Refresh tokens are **opaque random tokens**, stored hashed (SHA-256) in `refresh_tokens`, rotated on every refresh, revocable on logout. Access tokens are short-lived JWTs (15 min). | Secure session management (brief A). Adds one table beyond the brief's list. |
| D11 | API keys have the format `ef_live_<prefix>_<secret>`. Only the prefix and a SHA-256 hash of the secret are stored (the secret is 256 random bits, so a slow hash adds nothing); the full key is shown exactly once. | Brief J: never store plain-text API keys. Prefix allows O(1) lookup. |
| D12 | Workflow rules are stored as typed JSON config (`rule_type` + `params`) and executed by a `BusinessRule` strategy per type. New versions are immutable rows in `workflow_versions`; each transaction records the version it ran against. | Brief F: version history and auditable processing. |
| D13 | Region: **us-central1** for all GCP resources. | Most free-tier allowances (e2-micro, Cloud Storage 5 GB) apply only in US regions. Latency from India (~250 ms) is acceptable for a portfolio demo. |
| D14 | Frontend is a Next.js **static export** hosted on Firebase Hosting, calling the API directly with CORS. No Next.js server features. | Firebase Hosting free tier; avoids a second Cloud Run service for SSR. |
| D15 | **Spring Boot version — open question.** The brief says 3.x. Spring Boot 3.5.16 (June 2026) was the last open-source 3.x release; 3.x now gets fixes only through paid commercial support. Scaffold pins 3.5.16 to follow the brief. Recommended alternative: Spring Boot 4.0.x/4.1.x, which still runs on Java 17. Awaiting Joseph's decision before M1. | Unpatched CVEs would break NFR-5 and are an easy interview objection. |

## 2. Out of scope for v1.0

- OCR / AI extraction (explicitly excluded by the brief).
- Real email delivery (see D9).
- Multi-tenant user isolation beyond client-level scoping (users are internal staff; clients are API consumers).
- Payment execution — "transaction" here means an invoice processing transaction, not a money transfer.

## 3. Functional requirements

### A. Authentication & users (AUTH)
- AUTH-1 Register (email, password, full name). New users get DEVELOPER role; ADMIN assigns other roles.
- AUTH-2 Login returns access JWT (15 min) + refresh token (7 days).
- AUTH-3 Refresh rotates the refresh token; reuse of a rotated token revokes the whole token family.
- AUTH-4 Logout revokes the refresh token.
- AUTH-5 Roles ADMIN, MANAGER, DEVELOPER enforced with `@PreAuthorize`.
- AUTH-6 Profile view/update (name, password change with current-password check).
- AUTH-7 Password reset: request → single-use token (30 min, hashed) → reset.
- AUTH-8 BCrypt (cost 12) for passwords. Account lockout after 5 failed logins for 15 min.

### B. Business clients (CLIENT)
- CLIENT-1 CRUD clients (ADMIN, MANAGER). Delete is soft-delete.
- CLIENT-2 Generate API key (shown once), list keys (prefix, created, last used, status), revoke, regenerate.
- CLIENT-3 Client permissions: `INVOICE_SUBMIT`, `INVOICE_READ`, `TRANSACTION_READ`, `BULK_UPLOAD`.
- CLIENT-4 Limits: max invoice amount, daily transaction cap, requests per minute.
- CLIENT-5 API usage log per request (endpoint, status, latency) and per-client usage stats.

### C. Ingestion (INGEST)
- INGEST-1 `POST /invoices` JSON single invoice.
- INGEST-2 `POST /invoices/upload` XML file (one or many invoices).
- INGEST-3 `POST /invoices/bulk` CSV file or JSON array (max 1,000 rows).
- INGEST-4 Every request gets a correlation ID (`X-Correlation-Id` accepted or generated, echoed in response and logs via MDC).
- INGEST-5 Every invoice gets a unique transaction ID (UUID).
- INGEST-6 File limits: 5 MB, content-type + magic-byte check, XML with XXE disabled.
- INGEST-7 Duplicate request prevention via `Idempotency-Key` (24 h window) and invoice-number uniqueness per client.
- INGEST-8 Submission returns `202 Accepted` with transaction ID(s); processing is asynchronous.

### D. Validation engine (VAL)
- VAL-1 Field checks: invoice number pattern, supplier/customer name + tax ID, dates (due ≥ invoice date, invoice date not in far future), ISO-4217 currency, amounts ≥ 0 with 2-decimal scale.
- VAL-2 Consistency: Σ(line qty × unit price) = subtotal; subtotal + tax = total (±0.01).
- VAL-3 Duplicate invoice number per client.
- VAL-4 Rules are configurable: enable/disable, severity (ERROR/WARNING), parameters, stored in `validation_rules`.
- VAL-5 Errors are field-level: `{ field, code, message, rejectedValue }`.

### E. Transformation (XFORM)
- XFORM-1 JSON/XML/CSV → `NormalizedInvoice` via separate mapper classes per format.
- XFORM-2 `NormalizedInvoice` → JSON and XML output (`GET /invoices/{id}?format=xml`).

### F. Workflows (WF)
- WF-1 CRUD workflows (MANAGER, ADMIN): name, description, validation config, ordered rules, enabled flag.
- WF-2 Every update creates a new immutable version; history is listable.
- WF-3 Predefined rules: AMOUNT_THRESHOLD, SUPPLIER_VERIFICATION, DUPLICATE_DETECTION, CURRENCY_VALIDATION, MANDATORY_FIELDS.
- WF-4 Activate/deactivate; one active default workflow per client (or global default).

### G. Async processing (ASYNC)
- ASYNC-1 Flow: accept → persist transaction + outbox row (one DB transaction) → relay publishes → worker consumes → run validation + rules → update status → record results/events.
- ASYNC-2 Statuses: PENDING, PROCESSING, SUCCESSFUL, FAILED, RETRY_SCHEDULED, DEAD_LETTER.
- ASYNC-3 Ack only after the DB commit; nack/throw on transient failure.
- ASYNC-4 Pub/Sub adapter (prod) and Kafka adapter (local) pass the same contract test suite.

### H. Transactions (TXN)
- TXN-1 Stored fields exactly as listed in brief H.
- TXN-2 Search/filter by status, client, date range, invoice number, correlation ID; paginated and sortable.
- TXN-3 History: ordered `transaction_events` timeline.

### I. Retry & failure (RETRY)
- RETRY-1 Automatic retry for transient failures with exponential backoff + jitter.
- RETRY-2 `maxRetries` configurable (default 5).
- RETRY-3 Manual retry (`POST /transactions/{id}/retry`) for FAILED / DEAD_LETTER, by MANAGER/ADMIN.
- RETRY-4 After max retries → DEAD_LETTER with failure reason.
- RETRY-5 DLQ view, inspection, bulk reprocess.
- RETRY-6 A retry never creates a second invoice or double-applies results (D6).

### J. Audit & security (SEC)
- SEC-1 Audit log for: login/logout/failed login, user/role changes, client and key changes, workflow changes, manual retries, exports.
- SEC-2 Two security filter chains: JWT for `/api/v1/**` dashboard routes; API key (`X-API-Key`) for client ingestion routes.
- SEC-3 Rate limiting per API key and per IP on auth endpoints (Bucket4j + Redis).
- SEC-4 CORS restricted to configured origins.
- SEC-5 OWASP: parameterized queries only, XXE off, CSV formula-injection escaping on export, security headers, no stack traces in responses, dependency scanning in CI.
- SEC-6 Secrets via env vars locally and Secret Manager in GCP.

### K. Analytics (REPORT)
- REPORT-1 Summary KPIs: totals, success %, average processing time, pending count.
- REPORT-2 Daily volume, failure distribution by reason, per-client stats; date filters.
- REPORT-3 CSV export (streamed).

## 4. Non-functional requirements

| ID | Requirement |
|----|-------------|
| NFR-1 | p95 submission latency < 300 ms at 50 req/s on local Docker (measured with k6, results committed). |
| NFR-2 | Worker processes ≥ 100 invoices/s locally with Kafka (measured). |
| NFR-3 | Backend line coverage ≥ 75 % (JaCoCo), domain/services ≥ 85 %. |
| NFR-4 | Structured JSON logs with `correlationId`, `transactionId`, `clientId` in MDC. |
| NFR-5 | Zero high/critical findings from OWASP Dependency-Check at release. |
| NFR-6 | All metrics shown in the dashboard come from real database queries — no hard-coded or simulated numbers. |
| NFR-7 | Total GCP spend < ₹27,000 with billing alerts at ₹1,000 / ₹2,500 / ₹5,000. |

## 5. Change log

| Date | Change |
|------|--------|
| 2026-12-21 | Initial freeze. Added `refresh_tokens`, `outbox_events`, `idempotency_keys`, `password_reset_tokens` tables beyond the brief's list (D5, D6, D10). |
