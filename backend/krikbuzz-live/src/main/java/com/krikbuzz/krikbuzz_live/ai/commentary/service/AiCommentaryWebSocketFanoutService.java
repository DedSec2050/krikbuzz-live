package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.ai.commentary.event.AiCommentaryCreatedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AiCommentaryWebSocketFanoutService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    AiCommentaryWebSocketFanoutService.class
            );

    private final WebSocketSessionRegistry registry;

    public AiCommentaryWebSocketFanoutService(
            WebSocketSessionRegistry registry
    ) {
        this.registry = registry;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onCommentaryCreated(
            AiCommentaryCreatedEvent event
    ) {

        var commentary = event.commentary();

        try {

            registry.broadcastCommentary(
                    commentary.matchId(),
                    AiCommentaryWebSocketMessage.from(commentary)
            );

        } catch (RuntimeException exception) {

            log.error(
                    "Failed to broadcast commentary {} for match {}",
                    commentary.id(),
                    commentary.matchId(),
                    exception
            );
        }
    }
}