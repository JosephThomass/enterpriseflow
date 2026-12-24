# EnterpriseFlow

Enterprise invoice processing and transaction automation platform — Java 17, Spring Boot, PostgreSQL, event-driven processing (Google Cloud Pub/Sub in production, Apache Kafka locally), Next.js dashboard, deployed on Google Cloud.

> **Status: Milestone M0 (planning + scaffold).** Features are listed in [docs/CHECKLIST.md](docs/CHECKLIST.md) and are ticked only when implemented and tested. Nothing below the scaffold is claimed to work yet.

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
| Worker status | http://localhost:8081/internal/status |
| Kafka UI | http://localhost:8090 |

Useful commands: `docker compose ps` (status), `docker compose logs -f api` (API logs),
`docker compose up -d --build api` (rebuild after code changes), `docker compose down` (stop; data is kept).

## Develop in IntelliJ

Run `docker compose up -d postgres redis kafka kafka-init kafka-ui` for the infrastructure only, then run
`EnterpriseFlowApiApplication` from IntelliJ with the environment variable `POSTGRES_PASSWORD` set
(Run → Edit Configurations → Environment variables) to the same value as in `.env`.
Tests: Maven panel → enterpriseflow-parent → Lifecycle → verify.
