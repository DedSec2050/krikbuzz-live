
CREATE TABLE push_subscriptions (
    id UUID PRIMARY KEY,

    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    endpoint TEXT NOT NULL UNIQUE,
    p256dh VARCHAR(255) NOT NULL,
    auth VARCHAR(255) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_push_subscriptions_user
    ON push_subscriptions(user_id);


CREATE TABLE match_notification_preferences (
    id UUID PRIMARY KEY,

    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    match_id UUID NOT NULL REFERENCES matches(id) ON DELETE CASCADE,

    wickets_enabled BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_match_notification_preference_user_match
        UNIQUE (user_id, match_id)
);

CREATE INDEX idx_match_notification_preferences_match
    ON match_notification_preferences(match_id)
    WHERE wickets_enabled = TRUE;

CREATE INDEX idx_match_notification_preferences_user
    ON match_notification_preferences(user_id);
