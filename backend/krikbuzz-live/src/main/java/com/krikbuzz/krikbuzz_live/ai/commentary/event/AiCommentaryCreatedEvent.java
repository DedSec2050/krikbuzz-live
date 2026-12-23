package com.krikbuzz.krikbuzz_live.ai.commentary.event;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;

public record AiCommentaryCreatedEvent(
        AiCommentaryResponse commentary
) {
}