-- Module 2: business clients, API credentials, API usage logs.

CREATE TABLE business_clients (
    id                      UUID          PRIMARY KEY,
    name                    VARCHAR(150)  NOT NULL,
    code                    VARCHAR(40)   NOT NULL UNIQUE,
    contact_email           VARCHAR(255),
    status                  VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    permissions             VARCHAR(200)  NOT NULL,
    max_invoice_amount      NUMERIC(19,2),
    daily_transaction_limit INTEGER,
    rate_limit_per_minute   INTEGER       NOT NULL DEFAULT 60,
    default_workflow_id     UUID,
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    deleted_at              TIMESTAMPTZ,
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_clients_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED')),
    CONSTRAINT chk_clients_limits CHECK (rate_limit_per_minute > 0
        AND (max_invoice_amount IS NULL OR max_invoice_amount > 0)
        AND (daily_transaction_limit IS NULL OR daily_transaction_limit > 0))
);

CREATE TABLE api_credentials (
    id           UUID          PRIMARY KEY,
    client_id    UUID          NOT NULL REFERENCES business_clients (id),
    key_prefix   VARCHAR(20)   NOT NULL UNIQUE,
    key_hash     VARCHAR(64)   NOT NULL,
    name         VARCHAR(100)  NOT NULL,
    status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    created_by   UUID,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    last_used_at TIMESTAMPTZ,
    expires_at   TIMESTAMPTZ,
    revoked_at   TIMESTAMPTZ,
    CONSTRAINT chk_credentials_status CHECK (status IN ('ACTIVE', 'REVOKED'))
);
CREATE INDEX idx_api_credentials_client ON api_credentials (client_id);

CREATE TABLE api_usage_logs (
    id             UUID          PRIMARY KEY,
    client_id      UUID          NOT NULL REFERENCES business_clients (id),
    credential_id  UUID,
    method         VARCHAR(10)   NOT NULL,
    path           VARCHAR(255)  NOT NULL,
    status_code    INTEGER       NOT NULL,
    latency_ms     INTEGER       NOT NULL,
    correlation_id VARCHAR(64),
    occurred_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_api_usage_client_time ON api_usage_logs (client_id, occurred_at DESC);
CREATE INDEX idx_api_usage_time_brin ON api_usage_logs USING BRIN (occurred_at);
