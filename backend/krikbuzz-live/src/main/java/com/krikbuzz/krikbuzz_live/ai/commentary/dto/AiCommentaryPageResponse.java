package com.krikbuzz.krikbuzz_live.ai.commentary.dto;

import java.util.List;

public record AiCommentaryPageResponse(
        List<AiCommentaryResponse> commentaries,
        long nextSince,
        boolean hasMore
) {
}