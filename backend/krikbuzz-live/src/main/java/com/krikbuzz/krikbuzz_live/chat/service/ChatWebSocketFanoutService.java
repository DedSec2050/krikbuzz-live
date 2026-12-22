
package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage;
import com.krikbuzz.krikbuzz_live.chat.event.ChatMessageCreatedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class ChatWebSocketFanoutService {

    private static final Logger log =
            LoggerFactory.getLogger(ChatWebSocketFanoutService.class);

    private final WebSocketSessionRegistry registry;

    public ChatWebSocketFanoutService(
            WebSocketSessionRegistry registry
    ) {
        this.registry = registry;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onChatMessageCreated(
            ChatMessageCreatedEvent event
    ) {

        var message = event.message();

        try {

            registry.broadcastChat(
                    message.matchId(),
                    ChatWebSocketMessage.from(message)
            );

        } catch (RuntimeException exception) {

            log.error(
                    "Failed to broadcast chat message {} for match {}",
                    message.id(),
                    message.matchId(),
                    exception
            );
        }
    }
}
