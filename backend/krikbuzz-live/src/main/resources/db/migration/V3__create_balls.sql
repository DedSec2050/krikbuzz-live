
-- A ball must belong to an innings in the same match.
-- This composite unique constraint allows the database to enforce that relationship.
ALTER TABLE match_innings
    ADD CONSTRAINT uk_innings_id_match
    UNIQUE (id, match_id);


CREATE TABLE balls (
    id UUID PRIMARY KEY,

    match_id UUID NOT NULL,
    innings_id UUID NOT NULL,

    sequence_number BIGINT NOT NULL,
    over_number INTEGER NOT NULL,

    striker VARCHAR(100) NOT NULL,
    non_striker VARCHAR(100) NOT NULL,
    bowler VARCHAR(100) NOT NULL,

    runs_off_bat INTEGER NOT NULL DEFAULT 0,
    extras INTEGER NOT NULL DEFAULT 0,
    total_runs INTEGER NOT NULL DEFAULT 0,

    delivery_type VARCHAR(20) NOT NULL,
    is_legal_delivery BOOLEAN NOT NULL,

    wicket_type VARCHAR(30),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ball_innings_match
        FOREIGN KEY (innings_id, match_id)
        REFERENCES match_innings(id, match_id)
        ON DELETE CASCADE,

    CONSTRAINT uk_ball_match_sequence
        UNIQUE (match_id, sequence_number),

    CONSTRAINT chk_ball_sequence
        CHECK (sequence_number > 0),

    CONSTRAINT chk_ball_over_number
        CHECK (over_number > 0),

    CONSTRAINT chk_ball_runs
        CHECK (
            runs_off_bat >= 0
            AND extras >= 0
            AND total_runs >= 0
        ),

    CONSTRAINT chk_ball_total_runs
        CHECK (total_runs = runs_off_bat + extras),

    CONSTRAINT chk_ball_delivery_type
        CHECK (
            delivery_type IN (
                'NORMAL',
                'WIDE',
                'NO_BALL',
                'BYE',
                'LEG_BYE'
            )
        ),

    CONSTRAINT chk_ball_legal_delivery
        CHECK (
            (delivery_type IN ('WIDE', 'NO_BALL')
                AND is_legal_delivery = FALSE)
            OR
            (delivery_type IN ('NORMAL', 'BYE', 'LEG_BYE')
                AND is_legal_delivery = TRUE)
        ),

    CONSTRAINT chk_ball_wicket_type
        CHECK (
            wicket_type IS NULL
            OR wicket_type IN (
                'BOWLED',
                'CAUGHT',
                'LBW',
                'RUN_OUT',
                'STUMPED',
                'HIT_WICKET',
                'OBSTRUCTING_THE_FIELD',
                'RETIRED_OUT',
                'TIMED_OUT'
            )
        )
);


CREATE INDEX idx_balls_innings_over
    ON balls(innings_id, over_number, sequence_number);

CREATE INDEX idx_balls_match_sequence
    ON balls(match_id, sequence_number);
