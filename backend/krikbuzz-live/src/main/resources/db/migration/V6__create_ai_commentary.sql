CREATE TABLE ai_commentary (
    id UUID PRIMARY KEY,
    match_id UUID NOT NULL,
    ball_id UUID NOT NULL,
    commentary_text VARCHAR(2000) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    deployment VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ai_commentary_match
        FOREIGN KEY (match_id)
        REFERENCES matches(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_ai_commentary_ball
        FOREIGN KEY (ball_id)
        REFERENCES balls(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_ai_commentary_ball
        UNIQUE (ball_id),

    CONSTRAINT chk_ai_commentary_text
        CHECK (LENGTH(TRIM(commentary_text)) BETWEEN 1 AND 2000)
);

CREATE INDEX idx_ai_commentary_match_created
    ON ai_commentary(match_id, created_at);