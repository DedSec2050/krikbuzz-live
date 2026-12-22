
package com.krikbuzz.krikbuzz_live.chat.dto;

import java.util.List;
import java.util.UUID;

public record ChatHistoryResponse(
        UUID matchId,
        List<ChatMessageResponse> messages
) {
}
