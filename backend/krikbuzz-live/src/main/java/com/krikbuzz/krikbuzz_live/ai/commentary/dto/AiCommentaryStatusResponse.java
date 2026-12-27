package com.krikbuzz.krikbuzz_live.ai.commentary.dto;

public record AiCommentaryStatusResponse(
        boolean available,
        String mode
) {
}
