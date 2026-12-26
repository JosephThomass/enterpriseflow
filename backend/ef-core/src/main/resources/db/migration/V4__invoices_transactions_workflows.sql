-- Modules 3-5: workflows, invoices, transactions, validation, retries, outbox, idempotency.

CREATE TABLE workflows (
    id              UUID          PRIMARY KEY,
    name            VARCHAR(120)  NOT NULL UNIQUE,
    description     TEXT,
    active          BOOLEAN       NOT NULL DEFAULT FALSE,
    is_default      BOOLEAN       NOT NULL DEFAULT FALSE,
    current_version INTEGER       NOT NULL DEFAULT 1,
    created_by      UUID,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         BIGINT        NOT NULL DEFAULT 0
);
-- At most one default workflow.
CREATE UNIQUE INDEX uq_workflows_single_default ON workflows (is_default) WHERE is_default;

-- Immutable: every change to a workflow inserts a new row.
CREATE TABLE workflow_versions (
    id                UUID         PRIMARY KEY,
    workflow_id       UUID         NOT NULL REFERENCES workflows (id) ON DELETE CASCADE,
    version_number    INTEGER      NOT NULL,
    validation_config TEXT         NOT NULL,
    rules             TEXT         NOT NULL,
    change_note       TEXT,
    created_by        UUID,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_workflow_versions UNIQUE (workflow_id, version_number)
);

ALTER TABLE business_clients
    ADD CONSTRAINT fk_clients_default_workflow FOREIGN KEY (default_workflow_id) REFERENCES workflows (id);

CREATE TABLE invoices (
    id                 UUID           PRIMARY KEY,
    client_id          UUID           NOT NULL REFERENCES business_clients (id),
    invoice_number     VARCHAR(60)    NOT NULL,
    source_format      VARCHAR(10)    NOT NULL,
    supplier_name      VARCHAR(200),
    supplier_tax_id    VARCHAR(40),
    supplier_email     VARCHAR(255),
    customer_name      VARCHAR(200),
    customer_tax_id    VARCHAR(40),
    invoice_date       DATE,
    due_date           DATE,
    currency           VARCHAR(3),
    subtotal           NUMERIC(19,2),
    tax_amount         NUMERIC(19,2),
    total_amount       NUMERIC(19,2),
    raw_file_uri       VARCHAR(500),
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_invoices_client_number UNIQUE (client_id, invoice_number),
    CONSTRAINT chk_invoices_source CHECK (source_format IN ('JSON', 'XML', 'CSV'))
);
CREATE INDEX idx_invoices_client_created ON invoices (client_id, created_at DESC);
CREATE INDEX idx_invoices_supplier_dup ON invoices (client_id, supplier_tax_id, total_amount, invoice_date);

CREATE TABLE invoice_items (
    id          UUID           PRIMARY KEY,
    invoice_id  UUID           NOT NULL REFERENCES invoices (id) ON DELETE CASCADE,
    line_number INTEGER        NOT NULL,
    description VARCHAR(300),
    quantity    NUMERIC(19,4),
    unit_price  NUMERIC(19,4),
    tax_rate    NUMERIC(7,3),
    line_total  NUMERIC(19,2),
    CONSTRAINT uq_invoice_items_line UNIQUE (invoice_id, line_number)
);

CREATE TABLE transactions (
    id                     UUID          PRIMARY KEY,
    correlation_id         VARCHAR(64)   NOT NULL,
    client_id              UUID          NOT NULL REFERENCES business_clients (id),
    invoice_id             UUID          NOT NULL UNIQUE REFERENCES invoices (id),
    invoice_number         VARCHAR(60)   NOT NULL,
    status                 VARCHAR(20)   NOT NULL,
    workflow_version_id    UUID          REFERENCES workflow_versions (id),
    submitted_at           TIMESTAMPTZ   NOT NULL,
    processing_started_at  TIMESTAMPTZ,
    processed_at           TIMESTAMPTZ,
    processing_duration_ms BIGINT,
    retry_count            INTEGER       NOT NULL DEFAULT 0,
    next_attempt_at        TIMESTAMPTZ,
    failure_code           VARCHAR(60),
    failure_reason         TEXT,
    version                BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_transactions_status CHECK (status IN
        ('PENDING', 'PROCESSING', 'SUCCESSFUL', 'FAILED', 'RETRY_SCHEDULED', 'DEAD_LETTER'))
);
CREATE INDEX idx_transactions_status_submitted ON transactions (status, submitted_at DESC);
CREATE INDEX idx_transactions_client_submitted ON transactions (client_id, submitted_at DESC);
CREATE INDEX idx_transactions_correlation ON transactions (correlation_id);
CREATE INDEX idx_transactions_retry_due ON transactions (next_attempt_at) WHERE status = 'RETRY_SCHEDULED';

CREATE TABLE transaction_events (
    id             UUID          PRIMARY KEY,
    transaction_id UUID          NOT NULL REFERENCES transactions (id) ON DELETE CASCADE,
    event_type     VARCHAR(40)   NOT NULL,
    from_status    VARCHAR(20),
    to_status      VARCHAR(20),
    details        TEXT,
    actor          VARCHAR(120),
    occurred_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_transaction_events_tx ON transaction_events (transaction_id, occurred_at);

CREATE TABLE validation_rules (
    id          UUID          PRIMARY KEY,
    code        VARCHAR(60)   NOT NULL UNIQUE,
    name        VARCHAR(120)  NOT NULL,
    description TEXT,
    field       VARCHAR(60),
    params      TEXT          NOT NULL DEFAULT '{}',
    severity    VARCHAR(10)   NOT NULL DEFAULT 'ERROR',
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version     BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_validation_rules_severity CHECK (severity IN ('ERROR', 'WARNING'))
);

CREATE TABLE validation_results (
    id             UUID          PRIMARY KEY,
    transaction_id UUID          NOT NULL REFERENCES transactions (id) ON DELETE CASCADE,
    rule_id        UUID          REFERENCES validation_rules (id),
    source         VARCHAR(20)   NOT NULL,
    code           VARCHAR(60)   NOT NULL,
    field          VARCHAR(80),
    message        TEXT,
    rejected_value VARCHAR(200),
    severity       VARCHAR(10)   NOT NULL,
    passed         BOOLEAN       NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_validation_results_tx ON validation_results (transaction_id);

CREATE TABLE retry_attempts (
    id             UUID          PRIMARY KEY,
    transaction_id UUID          NOT NULL REFERENCES transactions (id) ON DELETE CASCADE,
    attempt_number INTEGER       NOT NULL,
    trigger        VARCHAR(20)   NOT NULL,
    outcome        VARCHAR(20)   NOT NULL,
    error_message  TEXT,
    scheduled_at   TIMESTAMPTZ,
    executed_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    requested_by   UUID,
    CONSTRAINT chk_retry_trigger CHECK (trigger IN ('AUTOMATIC', 'MANUAL', 'DLQ_REPROCESS'))
);
CREATE INDEX idx_retry_attempts_tx ON retry_attempts (transaction_id);
CREATE INDEX idx_retry_attempts_time ON retry_attempts (executed_at DESC);

-- Transactional outbox: written in the same DB transaction as the invoice, published by a relay.
CREATE TABLE outbox_events (
    id               UUID          PRIMARY KEY,
    aggregate_id     UUID          NOT NULL,
    event_type       VARCHAR(40)   NOT NULL,
    payload          TEXT          NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    published_at     TIMESTAMPTZ,
    publish_attempts INTEGER       NOT NULL DEFAULT 0,
    last_error       TEXT
);
CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at) WHERE published_at IS NULL;

CREATE TABLE idempotency_keys (
    client_id       UUID          NOT NULL REFERENCES business_clients (id),
    idem_key        VARCHAR(100)  NOT NULL,
    request_hash    VARCHAR(64)   NOT NULL,
    response_status INTEGER       NOT NULL,
    response_body   TEXT          NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    expires_at      TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (client_id, idem_key)
);
CREATE INDEX idx_idempotency_expires ON idempotency_keys (expires_at);

-- Seed: configurable validation rules (VAL-4).
INSERT INTO validation_rules (id, code, name, description, field, params, severity) VALUES
 ('00000000-0000-0000-0000-000000000101', 'INVOICE_NUMBER_FORMAT', 'Invoice number format', 'Invoice number must match the pattern', 'invoiceNumber', '{"pattern":"^[A-Za-z0-9/_-]{3,40}$"}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000102', 'INVOICE_DATE_NOT_FUTURE', 'Invoice date not in the future', 'Invoice date may be at most N days ahead', 'invoiceDate', '{"maxDaysAhead":3}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000103', 'DUE_DATE_AFTER_INVOICE_DATE', 'Due date after invoice date', 'Due date must not be before the invoice date', 'dueDate', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000104', 'CURRENCY_ISO_CODE', 'ISO 4217 currency', 'Currency must be a valid ISO 4217 code', 'currency', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000105', 'SUPPLIER_DETAILS', 'Supplier details present', 'Supplier name and tax ID are required', 'supplier', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000106', 'CUSTOMER_DETAILS', 'Customer details present', 'Customer name is required', 'customer', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000107', 'LINE_ITEMS_PRESENT', 'At least one line item', 'An invoice needs at least one line item', 'lineItems', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000108', 'NON_NEGATIVE_AMOUNTS', 'No negative amounts', 'Quantities, prices and totals must not be negative', 'totalAmount', '{}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000109', 'LINE_TOTALS_MATCH_SUBTOTAL', 'Lines add up to subtotal', 'Sum of quantity x unit price must equal the subtotal', 'subtotal', '{"tolerance":0.01}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000110', 'TOTAL_EQUALS_SUBTOTAL_PLUS_TAX', 'Total = subtotal + tax', 'Total must equal subtotal plus tax', 'totalAmount', '{"tolerance":0.01}', 'ERROR'),
 ('00000000-0000-0000-0000-000000000111', 'TAX_RATE_RANGE', 'Tax rate in range', 'Line tax rates must be between 0 and the maximum', 'lineItems', '{"maxRate":40}', 'WARNING');

-- Seed: default workflow using all five predefined business rules (WF-3).
INSERT INTO workflows (id, name, description, active, is_default, current_version) VALUES
 ('00000000-0000-0000-0000-000000000201', 'Standard invoice processing',
  'Default workflow: mandatory fields, currency, supplier verification, duplicate detection and an amount threshold.',
  TRUE, TRUE, 1);
INSERT INTO workflow_versions (id, workflow_id, version_number, validation_config, rules, change_note) VALUES
 ('00000000-0000-0000-0000-000000000301', '00000000-0000-0000-0000-000000000201', 1,
  '{"disabledValidationRules":[]}',
  '[{"type":"MANDATORY_FIELDS","params":{"fields":["supplier.email","customer.taxId"]}},
    {"type":"CURRENCY_VALIDATION","params":{"allowedCurrencies":["INR","USD","EUR","GBP"]}},
    {"type":"SUPPLIER_VERIFICATION","params":{"requireGstinFormat":true,"blockedTaxIds":["29BLOCK0000X1Z5"]}},
    {"type":"DUPLICATE_DETECTION","params":{"windowDays":30}},
    {"type":"AMOUNT_THRESHOLD","params":{"maxAmount":1000000}}]',
  'Initial version');
