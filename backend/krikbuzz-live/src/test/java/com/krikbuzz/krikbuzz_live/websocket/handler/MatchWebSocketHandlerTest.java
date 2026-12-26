
package com.krikbuzz.krikbuzz_live.websocket.handler;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryReplayService;
import com.krikbuzz.krikbuzz_live.websocket.auth.WebSocketAuthInterceptor;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;
import com.krikbuzz.krikbuzz_live.websocket.service.BallReplayService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class MatchWebSocketHandlerTest {

    private WebSocketSessionRegistry registry;
    private BallReplayService replayService;
    private AiCommentaryReplayService commentaryReplayService;
    private MatchWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        registry = mock(WebSocketSessionRegistry.class);
        replayService = mock(BallReplayService.class);
        commentaryReplayService = mock(AiCommentaryReplayService.class);

        handler = new MatchWebSocketHandler(
                registry,
                replayService,
                commentaryReplayService
        );
    }

    private WebSocketSession createSession(
            UUID matchId,
            long since,
            long commentarySince
    ) {
        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.MATCH_ID, matchId);
        attributes.put(WebSocketAuthInterceptor.SINCE, since);
        attributes.put(
                WebSocketAuthInterceptor.COMMENTARY_SINCE,
                commentarySince
        );

        when(session.getId()).thenReturn("session-1");
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);

        return session;
    }

    @Test
    void shouldRemoveSessionWhenConnectionCloses() {

        UUID matchId = UUID.randomUUID();
        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.MATCH_ID, matchId);

        when(session.getAttributes()).thenReturn(attributes);

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        verify(registry).remove(session, matchId);
    }

    @Test
    void shouldNotRemoveSessionWhenMatchIdIsMissing() {

        WebSocketSession session = mock(WebSocketSession.class);

        when(session.getAttributes()).thenReturn(new HashMap<>());

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        verifyNoInteractions(registry);
    }

    @Test
    void shouldRegisterAndReplayBallsAndCommentary() throws Exception {

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = createSession(
                matchId,
                10,
                8
        );

        when(replayService.getBallsAfter(matchId, 10))
                .thenReturn(java.util.List.of());

        when(commentaryReplayService.getAllAfter(matchId, 8))
                .thenReturn(java.util.List.of());

        handler.afterConnectionEstablished(session);

        verify(registry).register(session, matchId, 10, 8);

        verify(registry).completeReplay(
                "session-1",
                matchId,
                java.util.List.of()
        );

        verify(registry).completeCommentaryReplay(
                "session-1",
                matchId,
                java.util.List.of()
        );
    }

    @Test
    void shouldRemoveAndCloseSessionWhenBallReplayFails() throws Exception {

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = createSession(
                matchId,
                10,
                8
        );

        when(replayService.getBallsAfter(matchId, 10))
                .thenThrow(new RuntimeException("Database unavailable"));

        org.junit.jupiter.api.Assertions.assertThrows(
                RuntimeException.class,
                () -> handler.afterConnectionEstablished(session)
        );

        verify(registry).register(session, matchId, 10, 8);
        verify(registry).remove(session, matchId);

        verify(session).close(CloseStatus.SERVER_ERROR);
    }

    @Test
    void shouldRemoveAndCloseSessionWhenCommentaryReplayFails() throws Exception {

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = createSession(
                matchId,
                10,
                8
        );

        when(replayService.getBallsAfter(matchId, 10))
                .thenReturn(java.util.List.of());

        when(commentaryReplayService.getAllAfter(matchId, 8))
                .thenThrow(new RuntimeException("Commentary unavailable"));

        org.junit.jupiter.api.Assertions.assertThrows(
                RuntimeException.class,
                () -> handler.afterConnectionEstablished(session)
        );

        verify(registry).completeReplay(
                "session-1",
                matchId,
                java.util.List.of()
        );

        verify(registry).remove(session, matchId);
        verify(session).close(CloseStatus.SERVER_ERROR);
    }

    @Test
    void shouldRejectConnectionWhenMatchIdIsMissing() throws Exception {

        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.SINCE, 0L);

        when(session.getAttributes()).thenReturn(attributes);

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.BAD_DATA);
        verifyNoInteractions(registry);
    }

    @Test
    void shouldRejectConnectionWhenBallCursorIsMissing() throws Exception {

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.MATCH_ID, matchId);

        when(session.getAttributes()).thenReturn(attributes);

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.BAD_DATA);
        verifyNoInteractions(registry);
    }

    @Test
    void shouldDefaultMissingCommentaryCursorToZero() throws Exception {

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.MATCH_ID, matchId);
        attributes.put(WebSocketAuthInterceptor.SINCE, 0L);

        when(session.getId()).thenReturn("session-1");
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);

        when(replayService.getBallsAfter(matchId, 0))
                .thenReturn(java.util.List.of());

        when(commentaryReplayService.getAllAfter(matchId, 0))
                .thenReturn(java.util.List.of());

        assertDoesNotThrow(
                () -> handler.afterConnectionEstablished(session)
        );

        verify(registry).register(session, matchId, 0, 0);
    }
}
