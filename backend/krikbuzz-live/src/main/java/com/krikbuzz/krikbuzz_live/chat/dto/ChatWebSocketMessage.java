
package com.krikbuzz.krikbuzz_live.chat.dto;

public record ChatWebSocketMessage(
        String type,
        ChatMessageResponse message
) {

    public static ChatWebSocketMessage from(
            ChatMessageResponse message
    ) {
        return new ChatWebSocketMessage("chat", message);
    }
}
