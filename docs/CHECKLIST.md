# Requirements Checklist

Legend: ✅ done with test evidence · 🟡 in progress · ⬜ pending. An item is ticked only when code **and** a passing test (or committed measurement) exist; the evidence column links to them.

## Phase 0 — Planning
| Item | Status | Evidence |
|---|---|---|
| Finalized requirements | ✅ | [01-requirements.md](01-requirements.md) |
| System architecture | ✅ | [02-architecture.md](02-architecture.md) |
| ER diagram | ✅ | [03-er-diagram.md](03-er-diagram.md) |
| API contracts | ✅ | [04-api-contracts.md](04-api-contracts.md) |
| Project structure | ✅ | [05-project-structure.md](05-project-structure.md) |
| Milestones | ✅ | [06-milestones.md](06-milestones.md) |
| GCP cost estimate | ✅ | [07-gcp-cost-estimate.md](07-gcp-cost-estimate.md) |
| Repo scaffold builds (M0) | 🟡 | Joseph ran `mvn verify` → BUILD SUCCESS (22 Dec) |
| Runnable baseline: api + worker + dashboard in Docker Compose | 🟡 | frontend build verified; backend to be verified with `docker compose up --build` |

## Modules
| Area | IDs | Status |
|---|---|---|
| A. Auth & users | AUTH-1…8 | ⬜ M2 |
| B. Clients & API keys | CLIENT-1…5 | ⬜ M3 |
| C. Ingestion | INGEST-1…8 | ⬜ M4 |
| D. Validation | VAL-1…5 | ⬜ M5 |
| E. Transformation | XFORM-1…2 | ⬜ M4 |
| F. Workflows | WF-1…4 | ⬜ M5 |
| G. Async processing | ASYNC-1…4 | ⬜ M6/M7 |
| H. Transactions | TXN-1…3 | ⬜ M6 |
| I. Retry & failure | RETRY-1…6 | ⬜ M6 |
| J. Audit & security | SEC-1…6 | ⬜ M2/M3/M8 |
| K. Analytics | REPORT-1…3 | ⬜ M8 |
| Frontend (18 pages) | — | ⬜ M9 |
| Flyway migrations, all tables | — | ⬜ M1 |
| Demo data & samples | — | ⬜ M10 |
| Performance results (k6) | NFR-1, NFR-2 | ⬜ M10 |
| GCP deployment (approval gate) | — | ⬜ M11 |
| Billing alerts ₹1,000 / ₹2,500 / ₹5,000 | NFR-7 | ⬜ M11 day 1 |
| `infra/gcp/teardown.sh`, `kill-switch.md` | — | ⬜ M11 |
| README, screenshots, demo video | — | ⬜ M12 |
