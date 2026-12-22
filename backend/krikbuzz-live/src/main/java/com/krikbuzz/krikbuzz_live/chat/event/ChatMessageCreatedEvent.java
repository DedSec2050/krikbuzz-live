
package com.krikbuzz.krikbuzz_live.chat.event;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;

public record ChatMessageCreatedEvent(
        ChatMessageResponse message
) {
}
