# 06 — Development Milestones

Each milestone ends with: `mvn verify` green (unit + Testcontainers integration tests), frontend `npm run build && npm test` green where relevant, docs and `CHECKLIST.md` updated, and a tagged commit. A milestone is not "done" without test evidence in CI.

| # | Milestone | Requirements | Exit evidence |
|---|---|---|---|
| M0 | Planning (this folder) + repo scaffold, CI, Docker Compose infra | — | docs reviewed; skeleton builds in CI |
| M1 | Core persistence: Flyway baseline for all tables, entities, repositories | DB design | migration test on Testcontainers Postgres; ArchUnit rules |
| M2 | Auth & users: register/login/refresh/logout, roles, profile, password reset, lockout, audit of auth events | AUTH-*, SEC-1 (auth part) | controller + security integration tests |
| M3 | Clients & API keys: CRUD, key issue/revoke/regenerate, API-key filter, permissions, limits, Redis rate limiting, usage logging | CLIENT-*, SEC-2, SEC-3 | tests incl. 429 behaviour and hashed-key storage assertion |
| M4 | Ingestion + transformation: JSON/XML/CSV mappers, file checks, idempotency keys, correlation IDs, outbox write | INGEST-*, XFORM-* | parser tests with valid/invalid/malicious (XXE, oversized) samples |
| M5 | Validation engine + workflows: configurable rules, five predefined business rules, versioning, activate/deactivate | VAL-*, WF-* | rule unit tests; version-history integration test |
| M6 | Async processing: messaging port, Kafka adapter, worker, outbox relay, status machine, retries, DLQ, manual retry | ASYNC-*, RETRY-*, TXN-* | end-to-end test with Testcontainers Kafka: submit → SUCCESSFUL, transient → retry → SUCCESSFUL, poison → DEAD_LETTER, duplicate delivery → no double processing |
| M7 | Pub/Sub adapter + contract tests shared with Kafka (Pub/Sub emulator container) | ASYNC-4 | same contract suite green on both adapters |
| M8 | Reporting & audit APIs, CSV export, system health | REPORT-*, SEC-1 | aggregate queries verified against seeded data |
| M9 | Frontend: all 18 pages wired to real APIs | §4 pages | Playwright smoke tests per page; no dead buttons |
| M10 | Demo data, samples, Postman collection, k6 performance runs | §10 | committed k6 results |
| M11 | GCP deploy (**cost approval gate**): billing alerts, Cloud SQL, Redis VM, Pub/Sub, Cloud Run ×2, Firebase, Secret Manager, CI/CD | §7, §8 | public URLs, Swagger online, health green |
| M12 | Portfolio polish: README, screenshots, demo video script, final checklist audit | §10 | every checklist item ticked with a link to evidence |

## What Claude can and cannot do in this environment

- ✅ Write all code, tests, migrations, Dockerfiles, CI pipelines, scripts and docs; compile and run unit tests here.
- ⚠️ Testcontainers tests need a Docker daemon, which this workspace does not have; they run in GitHub Actions (and on Joseph's machine).
- ❌ Provision GCP resources or record the demo video. Joseph runs `infra/gcp/setup.sh` from his own machine/Cloud Shell after approving the cost, and records the video using the script in `docs/demo-script.md`.
