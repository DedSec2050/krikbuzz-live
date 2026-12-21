
CREATE TABLE matches (
    id UUID PRIMARY KEY,

    home_team VARCHAR(100) NOT NULL,
    away_team VARCHAR(100) NOT NULL,
    venue VARCHAR(150) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',

    current_innings INTEGER NOT NULL DEFAULT 0,
    last_ball_seq BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,

    CONSTRAINT chk_match_status
        CHECK (status IN ('SCHEDULED', 'LIVE', 'COMPLETED', 'ABANDONED')),

    CONSTRAINT chk_match_current_innings
        CHECK (current_innings BETWEEN 0 AND 2),

    CONSTRAINT chk_match_last_ball_seq
        CHECK (last_ball_seq >= 0),

    CONSTRAINT chk_match_different_teams
        CHECK (LOWER(home_team) <> LOWER(away_team))
);

CREATE INDEX idx_matches_status
    ON matches(status);


CREATE TABLE match_innings (
    id UUID PRIMARY KEY,

    match_id UUID NOT NULL,

    innings_number INTEGER NOT NULL,

    batting_team VARCHAR(100) NOT NULL,
    bowling_team VARCHAR(100) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',

    total_runs INTEGER NOT NULL DEFAULT 0,
    wickets SMALLINT NOT NULL DEFAULT 0,
    legal_balls INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,

    CONSTRAINT fk_innings_match
        FOREIGN KEY (match_id)
        REFERENCES matches(id)
        ON DELETE CASCADE,

    CONSTRAINT uk_match_innings_number
        UNIQUE (match_id, innings_number),

    CONSTRAINT chk_innings_number
        CHECK (innings_number IN (1, 2)),

    CONSTRAINT chk_innings_status
        CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),

    CONSTRAINT chk_innings_total_runs
        CHECK (total_runs >= 0),

    CONSTRAINT chk_innings_wickets
        CHECK (wickets BETWEEN 0 AND 10),

    CONSTRAINT chk_innings_legal_balls
        CHECK (legal_balls >= 0),

    CONSTRAINT chk_innings_different_teams
        CHECK (LOWER(batting_team) <> LOWER(bowling_team))
);

CREATE INDEX idx_match_innings_match_id
    ON match_innings(match_id);
