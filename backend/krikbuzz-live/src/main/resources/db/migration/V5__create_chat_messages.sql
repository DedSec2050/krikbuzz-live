
CREATE TABLE chat_messages (
    id UUID PRIMARY KEY,
    match_id UUID NOT NULL,
    user_id UUID NOT NULL,
    message_text VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_chat_messages_match
        FOREIGN KEY (match_id)
        REFERENCES matches(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_chat_messages_user
        FOREIGN KEY (user_id)
        REFERENCES users(id),

    CONSTRAINT chk_chat_messages_text
        CHECK (
            LENGTH(TRIM(message_text)) BETWEEN 1 AND 2000
        )
);

CREATE INDEX idx_chat_messages_match_created
    ON chat_messages(match_id, created_at);

CREATE INDEX idx_chat_messages_user
    ON chat_messages(user_id);
