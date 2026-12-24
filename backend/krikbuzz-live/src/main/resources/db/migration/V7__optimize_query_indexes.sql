-- The unique constraint already creates an index
-- on (match_id, sequence_number).
DROP INDEX IF EXISTS idx_balls_match_sequence;

-- Supports descending, deterministic chat history pagination.
CREATE INDEX IF NOT EXISTS idx_chat_messages_match_created_id
    ON chat_messages(match_id, created_at DESC, id DESC);