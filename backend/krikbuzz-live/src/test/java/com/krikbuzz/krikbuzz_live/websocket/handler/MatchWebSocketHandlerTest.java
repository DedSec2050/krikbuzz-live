package com.krikbuzz.krikbuzz_live.websocket.handler;

import com.krikbuzz.krikbuzz_live.websocket.auth.WebSocketAuthInterceptor;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;
import com.krikbuzz.krikbuzz_live.websocket.service.BallReplayService;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.*;

class MatchWebSocketHandlerTest {

    @Test
    void shouldRemoveSessionWhenConnectionCloses() {

        WebSocketSessionRegistry registry =
                mock(WebSocketSessionRegistry.class);

        BallReplayService replayService =
                mock(BallReplayService.class);

        MatchWebSocketHandler handler =
                new MatchWebSocketHandler(registry, replayService);

        UUID matchId = UUID.randomUUID();

        WebSocketSession session = mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();
        attributes.put(WebSocketAuthInterceptor.MATCH_ID, matchId);

        when(session.getAttributes()).thenReturn(attributes);

        handler.afterConnectionClosed(
                session,
                CloseStatus.NORMAL
        );

        verify(registry).remove(session, matchId);
    }
}