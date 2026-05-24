CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE accounts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    balance NUMERIC(18, 2) NOT NULL DEFAULT 0,
    currency VARCHAR(8) NOT NULL DEFAULT 'USD',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE transactions (
    id BIGSERIAL PRIMARY KEY,
    account_id BIGINT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    amount NUMERIC(18, 2) NOT NULL,
    merchant VARCHAR(255),
    features_json TEXT,
    status VARCHAR(32) NOT NULL,
    bank_status VARCHAR(32),
    ml_fraud_score DOUBLE PRECISION,
    ml_is_fraud BOOLEAN,
    spark_fraud_score DOUBLE PRECISION,
    spark_is_fraud BOOLEAN,
    spark_processed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_account ON transactions (account_id);
CREATE INDEX idx_transactions_created ON transactions (created_at);
CREATE INDEX idx_transactions_spark ON transactions (spark_processed) WHERE spark_processed = FALSE;

CREATE TABLE fraud_scores (
    id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL REFERENCES transactions (id) ON DELETE CASCADE,
    source VARCHAR(32) NOT NULL,
    score DOUBLE PRECISION,
    is_fraud BOOLEAN,
    details_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_fraud_scores_tx ON fraud_scores (transaction_id);

CREATE TABLE benchmark_runs (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    transaction_count BIGINT NOT NULL,
    duration_ms BIGINT,
    throughput_tps DOUBLE PRECISION,
    ml_avg_latency_ms DOUBLE PRECISION,
    ml_p95_latency_ms DOUBLE PRECISION,
    spark_note TEXT,
    extra_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
