package com.krikbuzz.krikbuzz_live.websocket.handler;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryReplayService;
import com.krikbuzz.krikbuzz_live.websocket.auth.WebSocketAuthInterceptor;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;
import com.krikbuzz.krikbuzz_live.websocket.service.BallReplayService;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.UUID;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionRegistry registry;
    private final BallReplayService replayService;
    private final AiCommentaryReplayService commentaryReplayService;

    public MatchWebSocketHandler(
            WebSocketSessionRegistry registry,
            BallReplayService replayService,
            AiCommentaryReplayService commentaryReplayService
    ) {
        this.registry = registry;
        this.replayService = replayService;
        this.commentaryReplayService = commentaryReplayService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session)
            throws Exception {

        Object matchIdAttribute = session.getAttributes()
                .get(WebSocketAuthInterceptor.MATCH_ID);

        Object sinceAttribute = session.getAttributes()
                .get(WebSocketAuthInterceptor.SINCE);

        Object commentarySinceAttribute = session.getAttributes()
                .get(WebSocketAuthInterceptor.COMMENTARY_SINCE);

        if (!(matchIdAttribute instanceof UUID matchId)
                || !(sinceAttribute instanceof Long since)
                || since < 0) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        long commentarySince = commentarySinceAttribute instanceof Long value
                ? value
                : 0L;

        if (commentarySince < 0) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        registry.register(session, matchId, since, commentarySince);

        try {
            var historicalBalls = replayService.getBallsAfter(matchId, since);

            registry.completeReplay(
                    session.getId(),
                    matchId,
                    historicalBalls
            );

            var historicalCommentary =
                    commentaryReplayService.getAllAfter(
                            matchId,
                            commentarySince
                    );

            registry.completeCommentaryReplay(
                    session.getId(),
                    matchId,
                    historicalCommentary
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
            TextMessage message
    ) throws Exception {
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