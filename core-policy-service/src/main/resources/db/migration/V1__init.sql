-- Core policy schema (PostgreSQL). Managed by Flyway.

CREATE TABLE customers (
    id          BIGSERIAL PRIMARY KEY,
    email       VARCHAR(255) NOT NULL UNIQUE,
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    dob         DATE NOT NULL,
    address     VARCHAR(255),
    kyc_status  VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (kyc_status IN ('PENDING', 'VERIFIED', 'REJECTED'))
);

CREATE TABLE policies (
    id              BIGSERIAL PRIMARY KEY,
    policy_number   VARCHAR(50) NOT NULL UNIQUE,
    customer_id     BIGINT NOT NULL REFERENCES customers (id),
    product_code    VARCHAR(50) NOT NULL,
    effective_date  DATE NOT NULL,
    expiry_date     DATE NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACTIVE', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT chk_policy_dates CHECK (expiry_date > effective_date)
);

CREATE TABLE claims (
    id             BIGSERIAL PRIMARY KEY,
    policy_id      BIGINT NOT NULL REFERENCES policies (id),
    claim_number   VARCHAR(50) NOT NULL UNIQUE,
    status         VARCHAR(20) NOT NULL DEFAULT 'FILED'
        CHECK (status IN ('FILED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'CLOSED')),
    incident_date  DATE NOT NULL,
    loss_amount    NUMERIC(15, 2) NOT NULL,
    adjuster_id    BIGINT,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE claim_events (
    id            BIGSERIAL PRIMARY KEY,
    claim_id      BIGINT NOT NULL REFERENCES claims (id),
    event_type    VARCHAR(50) NOT NULL,
    performed_by  BIGINT NOT NULL,
    notes         TEXT,
    event_ts      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_policies_customer ON policies (customer_id);
CREATE INDEX idx_claims_policy ON claims (policy_id);
CREATE INDEX idx_claim_events_claim ON claim_events (claim_id);
