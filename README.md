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

## Run locally (infrastructure only, for now)

```bash
cp .env.example .env          # set POSTGRES_PASSWORD
docker compose up -d          # Postgres, Redis, Kafka (KRaft), Kafka UI on :8090
cd backend && mvn verify      # build + tests (Java 17+)
```
