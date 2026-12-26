CREATE TABLE push_notification_deliveries (
    id UUID PRIMARY KEY,

    outbox_event_id UUID NOT NULL
        REFERENCES event_outbox(id) ON DELETE CASCADE,

    subscription_id UUID NOT NULL
        REFERENCES push_subscriptions(id) ON DELETE CASCADE,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    locked_by VARCHAR(150),
    locked_until TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    sent_at TIMESTAMPTZ,

    last_error TEXT,

    CONSTRAINT uk_push_delivery_event_subscription
        UNIQUE (outbox_event_id, subscription_id),

    CONSTRAINT chk_push_delivery_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),

    CONSTRAINT chk_push_delivery_attempts
        CHECK (attempts >= 0)
);

CREATE INDEX idx_push_delivery_pending
    ON push_notification_deliveries(next_attempt_at, created_at)
    WHERE status IN ('PENDING', 'PROCESSING');

CREATE INDEX idx_push_delivery_subscription
    ON push_notification_deliveries(subscription_id);