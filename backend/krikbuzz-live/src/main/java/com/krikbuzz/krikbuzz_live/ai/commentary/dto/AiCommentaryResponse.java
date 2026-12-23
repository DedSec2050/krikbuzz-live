package com.krikbuzz.krikbuzz_live.ai.commentary.dto;

import com.krikbuzz.krikbuzz_live.ai.commentary.entity.AiCommentary;

import java.time.Instant;
import java.util.UUID;

public record AiCommentaryResponse(
        UUID id,
        UUID matchId,
        UUID ballId,
        long sequence,
        int over,
        String text,
        String provider,
        String deployment,
        Instant createdAt
) {

    public static AiCommentaryResponse from(AiCommentary commentary) {
        return new AiCommentaryResponse(
                commentary.getId(),
                commentary.getMatch().getId(),
                commentary.getBall().getId(),
                commentary.getBall().getSequenceNumber(),
                commentary.getBall().getOverNumber(),
                commentary.getText(),
                commentary.getProvider(),
                commentary.getDeployment(),
                commentary.getCreatedAt()
        );
    }
}