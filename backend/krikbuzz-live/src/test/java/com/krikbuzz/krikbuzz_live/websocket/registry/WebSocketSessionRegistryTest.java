package com.krikbuzz.krikbuzz_live.websocket.registry;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebSocketSessionRegistryTest {

    private WebSocketSessionRegistry registry;
    private WebSocketSession session;

    private final UUID matchId = UUID.randomUUID();
    private final UUID inningsId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        registry = new WebSocketSessionRegistry(
                JsonMapper.builder().build()
        );

        session = mock(WebSocketSession.class);

        when(session.getId()).thenReturn("session-1");
        when(session.isOpen()).thenReturn(true);
    }

    @Test
    void shouldReplayHistoricalBallsInSequenceOrder() throws Exception {

        registry.register(session, matchId, 0);

        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(1), ball(2), ball(3))
        );

        verify(session, times(3)).sendMessage(any(TextMessage.class));

        var messages = captureMessages(3);

        assertSequenceOrder(messages, 1, 2, 3);
    }

    @Test
    void shouldBufferLiveBallsDuringReplay() throws Exception {

        registry.register(session, matchId, 0);

        // A new live delivery arrives while historical replay is running.
        registry.broadcast(ball(2));

        // Replay returns the earlier delivery.
        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(1))
        );

        verify(session, times(2)).sendMessage(any(TextMessage.class));

        var messages = captureMessages(2);

        assertSequenceOrder(messages, 1, 2);
    }

    @Test
    void shouldContinueLiveDeliveryAfterReplay() throws Exception {

        registry.register(session, matchId, 0);

        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(1), ball(2))
        );

        registry.broadcast(ball(3));
        registry.broadcast(ball(4));

        verify(session, times(4)).sendMessage(any(TextMessage.class));

        var messages = captureMessages(4);

        assertSequenceOrder(messages, 1, 2, 3, 4);
    }

    @Test
    void shouldHoldOutOfOrderDeliveryUntilGapIsFilled() throws Exception {

        registry.register(session, matchId, 0);

        registry.broadcast(ball(3));

        // Sequence 3 must not be sent before 1 and 2.
        verify(session, never()).sendMessage(any(TextMessage.class));

        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(1), ball(2))
        );

        verify(session, times(3)).sendMessage(any(TextMessage.class));

        var messages = captureMessages(3);

        assertSequenceOrder(messages, 1, 2, 3);
    }

    @Test
    void shouldNotSendMessagesAfterSessionRemoval() throws Exception {

        registry.register(session, matchId, 0);

        registry.remove(session, matchId);

        registry.broadcast(ball(1));

        verify(session, never()).sendMessage(any(TextMessage.class));
    }

    private BallResponse ball(long sequence) {
        return new BallResponse(
                "ball",
                UUID.randomUUID(),
                matchId,
                sequence,
                inningsId,
                1,
                "Demo Batter A",
                "Demo Batter B",
                "Demo Bowler",
                1,
                0,
                1,
                DeliveryType.NORMAL,
                true,
                null,
                Instant.EPOCH
        );
    }

    private List<TextMessage> captureMessages(int count) throws Exception {
        var captor = org.mockito.ArgumentCaptor
                .forClass(TextMessage.class);

        verify(session, times(count)).sendMessage(captor.capture());

        return captor.getAllValues();
    }

    private void assertSequenceOrder(
            List<TextMessage> messages,
            long... expectedSequences
    ) {
        assertEquals(expectedSequences.length, messages.size());

        for (int i = 0; i < expectedSequences.length; i++) {
            String payload = messages.get(i).getPayload();

            assertTrue(
                    payload.contains("\"seq\":" + expectedSequences[i]),
                    "Expected sequence " + expectedSequences[i]
                            + " in payload: " + payload
            );
        }
    }
}