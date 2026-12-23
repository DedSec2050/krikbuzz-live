
package com.krikbuzz.krikbuzz_live.websocket.registry;

import tools.jackson.databind.ObjectMapper;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WebSocketSessionRegistryChatTest {

    private ObjectMapper objectMapper;
    private WebSocketSessionRegistry registry;

    private UUID matchId;

    @BeforeEach
    void setUp() {

        objectMapper = mock(ObjectMapper.class);

        registry = new WebSocketSessionRegistry(objectMapper);

        matchId = UUID.randomUUID();

        whenSerializationSucceeds();
    }

    private void whenSerializationSucceeds() {
        try {
            when(objectMapper.writeValueAsString(
                    any(ChatWebSocketMessage.class)
            )).thenReturn("{\"type\":\"chat\"}");
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    private ChatWebSocketMessage createMessage(UUID targetMatchId) {

        ChatMessageResponse response = new ChatMessageResponse(
                UUID.randomUUID(),
                targetMatchId,
                UUID.randomUUID(),
                "Test Fan",
                "Great match!",
                Instant.now()
        );

        return ChatWebSocketMessage.from(response);
    }

    private WebSocketSession createSession(String sessionId) {

        WebSocketSession session = mock(WebSocketSession.class);

        when(session.getId()).thenReturn(sessionId);
        when(session.isOpen()).thenReturn(true);

        return session;
    }

    @Test
    void shouldBroadcastChatMessageToSingleConnectedFan()
            throws Exception {

        WebSocketSession session = createSession("fan-1");

        registry.register(session, matchId, 0);

        registry.broadcastChat(
                matchId,
                createMessage(matchId)
        );

        verify(session, times(1))
                .sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldBroadcastChatMessageToMultipleFans()
            throws Exception {

        WebSocketSession firstFan = createSession("fan-1");
        WebSocketSession secondFan = createSession("fan-2");
        WebSocketSession thirdFan = createSession("fan-3");

        registry.register(firstFan, matchId, 0);
        registry.register(secondFan, matchId, 0);
        registry.register(thirdFan, matchId, 0);

        registry.broadcastChat(
                matchId,
                createMessage(matchId)
        );

        verify(firstFan).sendMessage(any(TextMessage.class));
        verify(secondFan).sendMessage(any(TextMessage.class));
        verify(thirdFan).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldNotBroadcastToFansOfAnotherMatch()
            throws Exception {

        UUID anotherMatchId = UUID.randomUUID();

        WebSocketSession firstMatchFan =
                createSession("fan-match-1");

        WebSocketSession secondMatchFan =
                createSession("fan-match-2");

        registry.register(firstMatchFan, matchId, 0);
        registry.register(secondMatchFan, anotherMatchId, 0);

        registry.broadcastChat(
                matchId,
                createMessage(matchId)
        );

        verify(firstMatchFan).sendMessage(any(TextMessage.class));

        verify(secondMatchFan, never())
                .sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldContinueBroadcastingWhenOneSessionFails()
            throws Exception {

        WebSocketSession failingFan =
                createSession("failing-fan");

        WebSocketSession healthyFan =
                createSession("healthy-fan");

        doThrow(new IOException("Connection lost"))
                .when(failingFan)
                .sendMessage(any(TextMessage.class));

        registry.register(failingFan, matchId, 0);
        registry.register(healthyFan, matchId, 0);

        registry.broadcastChat(
                matchId,
                createMessage(matchId)
        );

        verify(failingFan).sendMessage(any(TextMessage.class));

        verify(healthyFan).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldNotFailWhenNoFansAreConnected() {

        ChatWebSocketMessage message = createMessage(matchId);

        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> registry.broadcastChat(matchId, message)
        );

        verifyNoInteractions(objectMapper);
    }
}
