
CREATE TABLE event_outbox (
    id UUID PRIMARY KEY,

    event_type VARCHAR(50) NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id UUID NOT NULL,

    match_id UUID NOT NULL REFERENCES matches(id),
    sequence_number BIGINT NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INTEGER NOT NULL DEFAULT 0,

    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    locked_by VARCHAR(150),
    locked_until TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ,
    last_error TEXT,

    CONSTRAINT uk_event_outbox_event_aggregate
        UNIQUE (event_type, aggregate_type, aggregate_id),

    CONSTRAINT chk_event_outbox_status
        CHECK (
            status IN ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED')
        ),

    CONSTRAINT chk_event_outbox_attempts
        CHECK (attempts >= 0),

    CONSTRAINT chk_event_outbox_sequence
        CHECK (sequence_number > 0)
);

CREATE INDEX idx_event_outbox_pending
    ON event_outbox(next_attempt_at, created_at, id)
    WHERE status IN ('PENDING', 'PROCESSING');

CREATE INDEX idx_event_outbox_match_sequence
    ON event_outbox(match_id, sequence_number);
