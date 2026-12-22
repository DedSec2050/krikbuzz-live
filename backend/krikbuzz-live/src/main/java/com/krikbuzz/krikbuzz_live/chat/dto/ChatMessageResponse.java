
package com.krikbuzz.krikbuzz_live.chat.dto;

import com.krikbuzz.krikbuzz_live.chat.entity.ChatMessage;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID id,
        UUID matchId,
        UUID userId,
        String userName,
        String text,
        Instant createdAt
) {

    public static ChatMessageResponse from(ChatMessage message) {

        return new ChatMessageResponse(
                message.getId(),
                message.getMatch().getId(),
                message.getUser().getId(),
                message.getUser().getName(),
                message.getText(),
                message.getCreatedAt()
        );
    }
}
