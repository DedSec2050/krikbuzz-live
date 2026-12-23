
package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage;
import com.krikbuzz.krikbuzz_live.chat.event.ChatMessageCreatedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatWebSocketFanoutServiceTest {

    @Mock
    private WebSocketSessionRegistry registry;

    private ChatWebSocketFanoutService fanoutService;

    private ChatMessageResponse message;

    @BeforeEach
    void setUp() {

        fanoutService = new ChatWebSocketFanoutService(registry);

        message = new ChatMessageResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Test Fan",
                "Great match!",
                Instant.now()
        );
    }

    @Test
    void shouldBroadcastCreatedChatMessage() {

        ChatMessageCreatedEvent event =
                new ChatMessageCreatedEvent(message);

        fanoutService.onChatMessageCreated(event);

        verify(registry).broadcastChat(
                eq(message.matchId()),
                eq(ChatWebSocketMessage.from(message))
        );
    }

    @Test
    void shouldNotPropagateBroadcastFailure() {

        ChatMessageCreatedEvent event =
                new ChatMessageCreatedEvent(message);

        doThrow(new IllegalStateException("WebSocket unavailable"))
                .when(registry)
                .broadcastChat(
                        eq(message.matchId()),
                        any(ChatWebSocketMessage.class)
                );

        assertDoesNotThrow(
                () -> fanoutService.onChatMessageCreated(event)
        );

        verify(registry).broadcastChat(
                eq(message.matchId()),
                any(ChatWebSocketMessage.class)
        );
    }

    @Test
    void shouldBroadcastOnlyOncePerEvent() {

        ChatMessageCreatedEvent event =
                new ChatMessageCreatedEvent(message);

        fanoutService.onChatMessageCreated(event);

        verify(registry, times(1)).broadcastChat(
                eq(message.matchId()),
                any(ChatWebSocketMessage.class)
        );
    }
}
