CREATE TABLE customers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    dob DATE NOT NULL,
    address VARCHAR(255),
    kyc_status ENUM('PENDING','VERIFIED','REJECTED') NOT NULL DEFAULT 'PENDING'
);

CREATE TABLE policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    policy_number VARCHAR(50) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    product_code VARCHAR(50) NOT NULL,
    effective_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    status ENUM('PENDING','ACTIVE','CANCELLED','EXPIRED') NOT NULL DEFAULT 'PENDING',
    CONSTRAINT fk_customer FOREIGN KEY (customer_id) REFERENCES customers(id)
);

CREATE TABLE claims (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    policy_id BIGINT NOT NULL,
    claim_number VARCHAR(50) NOT NULL UNIQUE,
    status ENUM('FILED','UNDER_REVIEW','APPROVED','REJECTED','CLOSED') NOT NULL DEFAULT 'FILED',
    incident_date DATE NOT NULL,
    loss_amount DECIMAL(15,2) NOT NULL,
    adjuster_id BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_policy FOREIGN KEY (policy_id) REFERENCES policies(id)
);

CREATE TABLE claim_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id BIGINT NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    performed_by BIGINT NOT NULL,
    notes TEXT,
    event_ts TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_claim FOREIGN KEY (claim_id) REFERENCES claims(id)
);
