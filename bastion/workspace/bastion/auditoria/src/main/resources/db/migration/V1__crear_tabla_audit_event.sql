CREATE TABLE audit_event (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(160) NOT NULL,
    schema_version INTEGER NOT NULL CHECK (schema_version >= 1),
    occurred_at TIMESTAMPTZ NOT NULL,
    aggregate_id VARCHAR(160) NOT NULL,
    correlation_id UUID NOT NULL,
    data JSONB NOT NULL,
    topic VARCHAR(200) NOT NULL,
    partition_id INTEGER NOT NULL CHECK (partition_id >= 0),
    record_offset BIGINT NOT NULL CHECK (record_offset >= 0),
    registered_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_audit_event_source UNIQUE (topic, partition_id, record_offset)
);

CREATE INDEX idx_audit_event_aggregate_occurred
    ON audit_event (aggregate_id, occurred_at);

CREATE INDEX idx_audit_event_correlation
    ON audit_event (correlation_id);
