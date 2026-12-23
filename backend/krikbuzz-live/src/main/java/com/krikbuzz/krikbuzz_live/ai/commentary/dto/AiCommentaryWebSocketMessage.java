package com.krikbuzz.krikbuzz_live.ai.commentary.dto;

public record AiCommentaryWebSocketMessage(
        String type,
        AiCommentaryResponse commentary
) {

    public static AiCommentaryWebSocketMessage from(
            AiCommentaryResponse commentary
    ) {
        return new AiCommentaryWebSocketMessage(
                "commentary",
                commentary
        );
    }
}