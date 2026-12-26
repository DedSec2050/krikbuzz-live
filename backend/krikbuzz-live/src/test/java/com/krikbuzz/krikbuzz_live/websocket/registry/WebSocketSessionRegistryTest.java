
package com.krikbuzz.krikbuzz_live.websocket.registry;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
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

    private void register() {
        registry.register(session, matchId, 0, 0);
    }

    @Test
    void shouldReplayHistoricalBallsInSequenceOrder() throws Exception {

        register();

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

        register();

        registry.broadcast(ball(2));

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

        register();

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

        register();

        registry.broadcast(ball(3));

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
    void shouldIgnoreDuplicateBallAfterDelivery() throws Exception {

        register();

        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(1))
        );

        registry.broadcast(ball(1));

        verify(session, times(1)).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldNotSendMessagesAfterSessionRemoval() throws Exception {

        register();

        registry.remove(session, matchId);

        registry.broadcast(ball(1));

        verify(session, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldReplayHistoricalCommentaryInSequenceOrder()
            throws Exception {

        register();

        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(
                        commentary(1),
                        commentary(2),
                        commentary(3)
                )
        );

        var messages = captureMessages(3);

        assertCommentarySequenceOrder(messages, 1, 2, 3);
    }

    @Test
    void shouldBufferLiveCommentaryDuringReplay()
            throws Exception {

        register();

        // Live commentary arrives before historical replay completes.
        AiCommentaryWebSocketMessage liveCommentary = commentary(2);

        registry.broadcastCommentary(matchId, liveCommentary);

        verify(session, never()).sendMessage(any(TextMessage.class));

        // Historical commentary is retrieved from the database.
        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(commentary(1))
        );

        var messages = captureMessages(2);

        assertCommentarySequenceOrder(messages, 1, 2);
    }

    @Test
    void shouldDeliverCommentaryOnlyOnceWhenPresentInHistoryAndLiveBuffer()
            throws Exception {

        register();

        AiCommentaryWebSocketMessage duplicate = commentary(1);

        registry.broadcastCommentary(matchId, duplicate);

        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(duplicate)
        );

        verify(session, times(1)).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldAllowLateEarlierCommentaryAfterReplay()
            throws Exception {

        register();

        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(commentary(5))
        );

        // A delayed worker publishes commentary for an earlier ball.
        registry.broadcastCommentary(
                matchId,
                commentary(3)
        );

        verify(session, times(2)).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldIgnoreDuplicateCommentaryAfterDelivery()
            throws Exception {

        register();

        AiCommentaryWebSocketMessage message = commentary(1);

        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(message)
        );

        registry.broadcastCommentary(matchId, message);

        verify(session, times(1)).sendMessage(any(TextMessage.class));
    }

    @Test
    void shouldKeepBallAndCommentaryCursorsIndependent()
            throws Exception {

        registry.register(session, matchId, 10, 5);

        registry.completeReplay(
                "session-1",
                matchId,
                List.of(ball(11))
        );

        registry.completeCommentaryReplay(
                "session-1",
                matchId,
                List.of(commentary(6))
        );

        var messages = captureMessages(2);

        assertTrue(messages.get(0).getPayload().contains("\"seq\":11"));
        assertTrue(messages.get(1).getPayload().contains("\"sequence\":6"));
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
                null,
                Instant.EPOCH
        );
    }

    private AiCommentaryWebSocketMessage commentary(long sequence) {

        AiCommentaryResponse response = new AiCommentaryResponse(
                UUID.randomUUID(),
                matchId,
                UUID.randomUUID(),
                sequence,
                1,
                "A delivery into the off side.",
                "azure-foundry",
                "test-deployment",
                Instant.EPOCH
        );

        return AiCommentaryWebSocketMessage.from(response);
    }

    private List<TextMessage> captureMessages(int count)
            throws Exception {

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

    private void assertCommentarySequenceOrder(
            List<TextMessage> messages,
            long... expectedSequences
    ) {

        assertEquals(expectedSequences.length, messages.size());

        for (int i = 0; i < expectedSequences.length; i++) {

            String payload = messages.get(i).getPayload();

            assertTrue(
                    payload.contains("\"sequence\":" + expectedSequences[i]),
                    "Expected commentary sequence " + expectedSequences[i]
                            + " in payload: " + payload
            );
        }
    }
}
