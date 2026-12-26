# 03 — Database Design & ER Diagram

PostgreSQL 16, migrations by Flyway (`ef-core/src/main/resources/db/migration`). All primary keys are `uuid` (generated in the app with UUIDv7 for index locality) except lookup tables. Every table has `created_at timestamptz not null default now()`; mutable tables also have `updated_at` and a `version bigint` for optimistic locking. Money is `numeric(19,2)`; currency is `char(3)`.

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    users ||--o{ refresh_tokens : owns
    users ||--o{ password_reset_tokens : requests
    users ||--o{ audit_logs : performs

    business_clients ||--o{ api_credentials : issues
    business_clients ||--o{ api_usage_logs : generates
    business_clients ||--o{ invoices : submits
    business_clients ||--o{ transactions : owns
    business_clients ||--o{ idempotency_keys : uses
    business_clients }o--o| workflows : "default workflow"

    invoices ||--|{ invoice_items : contains
    invoices ||--|| transactions : "processed by"

    workflows ||--|{ workflow_versions : versions
    workflow_versions ||--o{ transactions : "applied to"

    transactions ||--o{ transaction_events : timeline
    transactions ||--o{ validation_results : produces
    transactions ||--o{ retry_attempts : retries
    transactions ||--o{ outbox_events : emits

    validation_rules ||--o{ validation_results : evaluates

    users {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        boolean enabled
        int failed_login_count
        timestamptz locked_until
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }
    roles {
        smallint id PK
        varchar name UK "ADMIN, MANAGER, DEVELOPER"
    }
    user_roles {
        uuid user_id PK,FK
        smallint role_id PK,FK
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        char token_hash UK "sha-256"
        uuid family_id
        timestamptz expires_at
        timestamptz revoked_at
        uuid replaced_by
    }
    password_reset_tokens {
        uuid id PK
        uuid user_id FK
        char token_hash UK
        timestamptz expires_at
        timestamptz used_at
    }
    business_clients {
        uuid id PK
        varchar name
        varchar code UK
        varchar contact_email
        varchar status "ACTIVE, SUSPENDED, DELETED"
        jsonb permissions
        numeric max_invoice_amount
        int daily_transaction_limit
        int rate_limit_per_minute
        uuid default_workflow_id FK
        timestamptz deleted_at
        bigint version
    }
    api_credentials {
        uuid id PK
        uuid client_id FK
        varchar key_prefix UK
        varchar key_hash
        varchar name
        varchar status "ACTIVE, REVOKED"
        timestamptz last_used_at
        timestamptz expires_at
        timestamptz revoked_at
        uuid created_by FK
    }
    invoices {
        uuid id PK
        uuid client_id FK
        varchar invoice_number
        varchar source_format "JSON, XML, CSV"
        varchar supplier_name
        varchar supplier_tax_id
        varchar customer_name
        varchar customer_tax_id
        date invoice_date
        date due_date
        char currency
        numeric subtotal
        numeric tax_amount
        numeric total_amount
        varchar raw_file_uri
        jsonb normalized_payload
    }
    invoice_items {
        uuid id PK
        uuid invoice_id FK
        int line_number
        varchar description
        numeric quantity
        numeric unit_price
        numeric tax_rate
        numeric line_total
    }
    transactions {
        uuid id PK
        uuid correlation_id
        uuid client_id FK
        uuid invoice_id FK,UK
        varchar invoice_number
        varchar status
        uuid workflow_version_id FK
        timestamptz submitted_at
        timestamptz processing_started_at
        timestamptz processed_at
        bigint processing_duration_ms
        int retry_count
        timestamptz next_attempt_at
        varchar failure_code
        text failure_reason
        bigint version
    }
    transaction_events {
        uuid id PK
        uuid transaction_id FK
        varchar event_type
        varchar from_status
        varchar to_status
        jsonb details
        varchar actor
        timestamptz occurred_at
    }
    validation_rules {
        uuid id PK
        varchar code UK
        varchar name
        varchar field
        varchar rule_type
        jsonb params
        varchar severity "ERROR, WARNING"
        boolean enabled
    }
    validation_results {
        uuid id PK
        uuid transaction_id FK
        uuid rule_id FK
        varchar field
        varchar code
        text message
        varchar rejected_value
        varchar severity
        boolean passed
    }
    workflows {
        uuid id PK
        varchar name UK
        text description
        boolean active
        int current_version
        uuid created_by FK
        bigint version
    }
    workflow_versions {
        uuid id PK
        uuid workflow_id FK
        int version_number
        jsonb validation_config
        jsonb rules "ordered list of rule_type + params"
        text change_note
        uuid created_by FK
    }
    retry_attempts {
        uuid id PK
        uuid transaction_id FK
        int attempt_number
        varchar trigger "AUTOMATIC, MANUAL, DLQ_REPROCESS"
        varchar outcome
        text error_message
        timestamptz scheduled_at
        timestamptz executed_at
        uuid requested_by FK
    }
    outbox_events {
        uuid id PK
        uuid aggregate_id
        varchar event_type
        jsonb payload
        timestamptz published_at
        int publish_attempts
    }
    idempotency_keys {
        uuid client_id PK,FK
        varchar idem_key PK
        char request_hash
        int response_status
        jsonb response_body
        timestamptz expires_at
    }
    audit_logs {
        uuid id PK
        uuid actor_user_id FK
        varchar actor_type "USER, CLIENT, SYSTEM"
        varchar action
        varchar entity_type
        uuid entity_id
        jsonb before_state
        jsonb after_state
        varchar ip_address
        uuid correlation_id
        timestamptz occurred_at
    }
    api_usage_logs {
        uuid id PK
        uuid client_id FK
        uuid credential_id FK
        varchar method
        varchar path
        int status_code
        int latency_ms
        uuid correlation_id
        timestamptz occurred_at
    }
```

## Key constraints and indexes

| Table | Constraint / index | Purpose |
|---|---|---|
| invoices | `UNIQUE (client_id, invoice_number)` | duplicate invoice prevention (VAL-3, RETRY-6) |
| invoices | `CHECK (total_amount >= 0 AND tax_amount >= 0 AND due_date >= invoice_date)` | defence in depth |
| transactions | `UNIQUE (invoice_id)` | one processing transaction per invoice |
| transactions | `INDEX (status, submitted_at DESC)` | monitoring list, DLQ view |
| transactions | `INDEX (client_id, submitted_at DESC)` | client filtering, per-client reports |
| transactions | `INDEX (correlation_id)` | search by correlation ID |
| transactions | partial `INDEX (next_attempt_at) WHERE status = 'RETRY_SCHEDULED'` | retry scheduler |
| outbox_events | partial `INDEX (created_at) WHERE published_at IS NULL` | relay polling with `FOR UPDATE SKIP LOCKED` |
| transaction_events | `INDEX (transaction_id, occurred_at)` | history timeline |
| api_credentials | `UNIQUE (key_prefix)` | O(1) key lookup |
| api_usage_logs, audit_logs | `BRIN (occurred_at)` | cheap time-range scans on append-only tables |
| workflow_versions | `UNIQUE (workflow_id, version_number)` | immutable version history |
| idempotency_keys | PK `(client_id, idem_key)` + `INDEX (expires_at)` | idempotent submission, nightly purge |

## Concurrency rules

1. Status transitions use `UPDATE ... WHERE id = ? AND status IN (...) AND version = ?`; zero rows updated means another worker or a duplicate delivery got there first.
2. The outbox relay and retry scheduler use `SELECT ... FOR UPDATE SKIP LOCKED LIMIT n`, so several instances can run without double publishing.
3. API-key `last_used_at` and usage logs are written asynchronously (batched) so they never block the request path.
4. Report aggregates read from the primary with `READ COMMITTED`; the summary endpoint caches results in Redis for 30 s.
