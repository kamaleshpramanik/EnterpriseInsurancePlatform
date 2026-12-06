-- Users and roles for login, plus columns needed by the policy and claim workflows.

CREATE TABLE app_users (
    id             BIGSERIAL PRIMARY KEY,
    username       VARCHAR(50)  NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    role           VARCHAR(30)  NOT NULL
        CHECK (role IN ('ADMIN', 'UNDERWRITER', 'CLAIMS_ADJUSTER', 'AGENT')),
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE customers
    ADD COLUMN phone       VARCHAR(30),
    ADD COLUMN created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE policies
    ADD COLUMN coverage_amount   NUMERIC(15, 2) NOT NULL DEFAULT 0 CHECK (coverage_amount >= 0),
    ADD COLUMN premium           NUMERIC(15, 2),
    ADD COLUMN renewed_from_id   BIGINT REFERENCES policies (id),
    ADD COLUMN created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE policies ALTER COLUMN coverage_amount DROP DEFAULT;

ALTER TABLE claims
    ADD COLUMN description TEXT,
    ADD CONSTRAINT fk_claim_adjuster FOREIGN KEY (adjuster_id) REFERENCES app_users (id),
    ADD CONSTRAINT chk_loss_amount CHECK (loss_amount > 0);

ALTER TABLE claim_events
    ADD CONSTRAINT fk_event_user FOREIGN KEY (performed_by) REFERENCES app_users (id);

-- Human-readable numbers such as POL-2026-000001 and CLM-2026-000001
CREATE SEQUENCE policy_number_seq;
CREATE SEQUENCE claim_number_seq;

CREATE INDEX idx_policies_status ON policies (status);
CREATE INDEX idx_claims_status ON claims (status);
