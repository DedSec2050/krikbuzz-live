package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.websocket.event.BallRecordedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WebSocketFanoutService {

    private final WebSocketSessionRegistry registry;

    public WebSocketFanoutService(WebSocketSessionRegistry registry) {
        this.registry = registry;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallRecorded(BallRecordedEvent event) {
        registry.broadcast(event.ball());
    }
}