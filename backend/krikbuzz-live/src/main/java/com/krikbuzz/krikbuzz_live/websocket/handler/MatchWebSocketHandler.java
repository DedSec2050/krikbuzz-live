package com.krikbuzz.krikbuzz_live.websocket.handler;

import com.krikbuzz.krikbuzz_live.websocket.auth.WebSocketAuthInterceptor;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;
import com.krikbuzz.krikbuzz_live.websocket.service.BallReplayService;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.UUID;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionRegistry registry;
    private final BallReplayService replayService;

    public MatchWebSocketHandler(
            WebSocketSessionRegistry registry,
            BallReplayService replayService
    ) {
        this.registry = registry;
        this.replayService = replayService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session)
            throws Exception {

        UUID matchId = (UUID) session.getAttributes()
                .get(WebSocketAuthInterceptor.MATCH_ID);

        Long since = (Long) session.getAttributes()
                .get(WebSocketAuthInterceptor.SINCE);

        if (matchId == null || since == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        // Register first, so new deliveries are buffered during replay.
        registry.register(session, matchId, since);

        try {
            var historicalBalls = replayService.getBallsAfter(
                    matchId,
                    since
            );

            registry.completeReplay(
                    session.getId(),
                    matchId,
                    historicalBalls
            );

        } catch (Exception exception) {
            registry.remove(session, matchId);

            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }

            throw exception;
        }
    }

    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            org.springframework.web.socket.TextMessage message
    ) throws Exception {

        // This endpoint is a server-to-client delivery feed.
        // Client messages are not supported.
        session.close(CloseStatus.NOT_ACCEPTABLE);
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status
    ) {
        Object matchId = session.getAttributes()
                .get(WebSocketAuthInterceptor.MATCH_ID);

        if (matchId instanceof UUID id) {
            registry.remove(session, id);
        }
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception
    ) throws Exception {

        Object matchId = session.getAttributes()
                .get(WebSocketAuthInterceptor.MATCH_ID);

        if (matchId instanceof UUID id) {
            registry.remove(session, id);
        }

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }
}