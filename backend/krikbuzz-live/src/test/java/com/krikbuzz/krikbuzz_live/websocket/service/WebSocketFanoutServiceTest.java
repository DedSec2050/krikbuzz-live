package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.websocket.event.BallRecordedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;

class WebSocketFanoutServiceTest {

    @Test
    void shouldRecoverCommittedDeliveriesBeforeBroadcasting() {

        WebSocketSessionRegistry registry =
                mock(WebSocketSessionRegistry.class);

        BallReplayService replayService =
                mock(BallReplayService.class);

        WebSocketFanoutService fanout =
                new WebSocketFanoutService(registry, replayService);

        UUID matchId = UUID.randomUUID();

        BallResponse first = ball(matchId, 1);
        BallResponse second = ball(matchId, 2);

        when(replayService.getBallsAfter(matchId, 0))
                .thenReturn(List.of(first, second));

        // The listener receives sequence 2, but sequence 1 is also
        // recovered from PostgreSQL.
        fanout.onBallRecorded(new BallRecordedEvent(second));

        verify(registry).broadcast(first);
        verify(registry).broadcast(second);

        // A late duplicate event must not be broadcast again.
        fanout.onBallRecorded(new BallRecordedEvent(first));

        verify(registry, times(1)).broadcast(first);
        verify(registry, times(1)).broadcast(second);
    }

    private BallResponse ball(UUID matchId, long sequence) {
        return new BallResponse(
                "ball",
                UUID.randomUUID(),
                matchId,
                sequence,
                UUID.randomUUID(),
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
}