# EnterpriseFlow

Enterprise invoice processing and transaction automation platform — Java 17, Spring Boot, PostgreSQL, event-driven processing (Google Cloud Pub/Sub in production, Apache Kafka locally), Next.js dashboard, deployed on Google Cloud.

> **Status:** all application modules are implemented (auth, clients & API keys, JSON/XML/CSV ingestion, validation engine, workflows, outbox + Kafka async processing with retries and DLQ, reports, audit, 24 dashboard pages). GCP deployment and measured performance results are still pending. See [docs/CHECKLIST.md](docs/CHECKLIST.md) for exactly what is done and how it was verified.

## What it does

1. A client system (API key) or a staff user submits invoices as JSON, an XML file or a CSV file.
2. The API validates the structure, rejects duplicates, and stores the invoice, a `PENDING` transaction and an **outbox** event in one database transaction, then answers `202 Accepted`.
3. A relay publishes the event to **Kafka** (local) or **Google Cloud Pub/Sub** (deployed).
4. The **worker** claims the transaction with a guarded `UPDATE` (safe against duplicate deliveries), runs the configurable validation rules and the client's workflow rules, and records every result.
5. Transient failures are retried with exponential backoff; when the budget runs out the transaction moves to the **dead-letter queue**, where an operator can reprocess it.
6. The dashboard shows live analytics, every transaction's timeline, failures, retries, the DLQ, workflows, clients, API keys, users, the audit log and system health.

## Design documents

| Doc | Contents |
|---|---|
| [01 Requirements](docs/01-requirements.md) | Finalized requirements with IDs, scope decisions, NFRs |
| [02 Architecture](docs/02-architecture.md) | Deployed and local topology, hexagonal modules, processing sequence, retry model, security |
| [03 Database](docs/03-er-diagram.md) | ER diagram, constraints, indexes, concurrency rules |
| [04 API contracts](docs/04-api-contracts.md) | `/api/v1` endpoints, error format, pagination |
| [05 Project structure](docs/05-project-structure.md) | Repository layout |
| [06 Milestones](docs/06-milestones.md) | M0–M12 with exit criteria |
| [07 GCP cost estimate](docs/07-gcp-cost-estimate.md) | Per-service costs, scenarios, billing alerts, teardown |

## Run everything locally (Docker only)

You need Docker Desktop. No local Java, Maven or Node is required for this path.

```bash
cp .env.example .env            # then set POSTGRES_PASSWORD
docker compose up -d --build    # first build takes several minutes
```

| What | URL |
|---|---|
| Dashboard | http://localhost:3000 |
| API info | http://localhost:8080/api/v1/system/info |
| API health | http://localhost:8080/actuator/health |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Worker status | http://localhost:8081/internal/status |
| Kafka UI | http://localhost:8090 |

Demo login (created on first start from `.env`): `admin@enterpriseflow.dev` / `Admin12345`.
Demo scenarios (valid, invalid, duplicate, retry, dead-letter, bulk): see [samples/README.md](samples/README.md).

Useful commands: `docker compose ps` (status), `docker compose logs -f api` (API logs),
`docker compose up -d --build api` (rebuild after code changes), `docker compose down` (stop; data is kept).

## Develop in IntelliJ

Run `docker compose up -d postgres redis kafka kafka-init kafka-ui` for the infrastructure only, then run
`EnterpriseFlowApiApplication` from IntelliJ with the environment variable `POSTGRES_PASSWORD` set
(Run → Edit Configurations → Environment variables) to the same value as in `.env`.
Tests: Maven panel → enterpriseflow-parent → Lifecycle → verify.

## Tech stack

Java 17 · Spring Boot 3.5 (Web, Security, Data JPA, Validation, Kafka) · PostgreSQL 16 + Flyway · Redis (rate limiting) · Apache Kafka (local) / Google Cloud Pub/Sub (GCP) · JWT (jjwt) · springdoc OpenAPI · Next.js 15 + React 19 + TypeScript + Tailwind CSS + Recharts · Docker Compose · GitHub Actions.

## Project layout

| Path | Contents |
|---|---|
| `backend/ef-core` | Domain, services, persistence, Flyway migrations. No web or broker code. |
| `backend/ef-api` | REST API, security (JWT + API keys + rate limiting), outbox relay, Kafka/Pub/Sub publishers |
| `backend/ef-worker` | Kafka consumer with backoff + DLT, Pub/Sub push endpoint |
| `frontend` | Next.js dashboard (static export) |
| `samples` | Demo invoices and API examples |
| `infra/k6` | Load-test script |
| `docs` | Requirements, architecture, ER diagram, API contracts, cost estimate, checklist |
