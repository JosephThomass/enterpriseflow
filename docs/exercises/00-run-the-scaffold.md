# Exercise 0 — Run the scaffold

1. `cp .env.example .env` and set `POSTGRES_PASSWORD`.
2. `docker compose up -d`, then open Kafka UI at http://localhost:8090.
3. `cd backend && mvn verify` — `TransactionStatusTest` should pass.
   (This scaffold was written without being compiled; report any failure.)
4. Read `TransactionStatus.java` and `docs/02-architecture.md` §4.

Questions:
- Why can a FAILED transaction go back to PENDING but a SUCCESSFUL one cannot?
- Why does the worker update status with `WHERE status IN (...)` instead of just setting it?
