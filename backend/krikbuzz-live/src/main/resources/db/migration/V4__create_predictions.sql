
-- Required for the composite foreign key below.
ALTER TABLE match_innings
    ADD CONSTRAINT uk_match_innings_id_match
    UNIQUE (id, match_id);

CREATE TABLE predictions (
    id UUID PRIMARY KEY,

    user_id UUID NOT NULL,
    match_id UUID NOT NULL,
    innings_id UUID NOT NULL,

    over_number INTEGER NOT NULL,

    bucket VARCHAR(20) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    points INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    scored_at TIMESTAMPTZ,

    CONSTRAINT fk_predictions_user
        FOREIGN KEY (user_id)
        REFERENCES users(id),

    CONSTRAINT fk_predictions_match
        FOREIGN KEY (match_id)
        REFERENCES matches(id),

    CONSTRAINT fk_predictions_innings_match
        FOREIGN KEY (innings_id, match_id)
        REFERENCES match_innings(id, match_id),

    CONSTRAINT uk_prediction_user_over
        UNIQUE (user_id, match_id, innings_id, over_number),

    CONSTRAINT chk_prediction_over_number
        CHECK (over_number >= 1),

    CONSTRAINT chk_prediction_bucket
        CHECK (bucket IN (
            'ZERO_TO_FIVE',
            'SIX_TO_TEN',
            'ELEVEN_PLUS'
        )),

    CONSTRAINT chk_prediction_status
        CHECK (status IN ('PENDING', 'SCORED')),

    CONSTRAINT chk_prediction_points
        CHECK (points >= 0),

    CONSTRAINT chk_prediction_scored_at
        CHECK (
            (status = 'PENDING' AND scored_at IS NULL)
            OR
            (status = 'SCORED' AND scored_at IS NOT NULL)
        )
);

CREATE INDEX idx_predictions_match_leaderboard
    ON predictions(match_id, points DESC);

CREATE INDEX idx_predictions_innings_over
    ON predictions(innings_id, over_number);

CREATE INDEX idx_predictions_user
    ON predictions(user_id);
