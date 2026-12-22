package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.websocket.event.BallRecordedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketFanoutService {

    private final WebSocketSessionRegistry registry;
    private final BallReplayService replayService;

    private final ConcurrentHashMap<UUID, Long> publishedSequences =
            new ConcurrentHashMap<>();

    private final ConcurrentHashMap<UUID, Object> matchLocks =
            new ConcurrentHashMap<>();

    public WebSocketFanoutService(
            WebSocketSessionRegistry registry,
            BallReplayService replayService
    ) {
        this.registry = registry;
        this.replayService = replayService;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallRecorded(BallRecordedEvent event) {

        BallResponse ball = event.ball();
        UUID matchId = ball.matchId();

        Object lock = matchLocks.computeIfAbsent(
                matchId,
                ignored -> new Object()
        );

        synchronized (lock) {

            long lastPublished = publishedSequences.getOrDefault(
                    matchId,
                    0L
            );

            if (ball.seq() <= lastPublished) {
                return;
            }

            // Recover all committed deliveries after the last published
            // sequence, including any event missed during an application
            // interruption.
            var committedBalls = replayService.getBallsAfter(
                    matchId,
                    lastPublished
            );

            long latestSequence = lastPublished;

            for (BallResponse committedBall : committedBalls) {
                registry.broadcast(committedBall);
                latestSequence = committedBall.seq();
            }

            publishedSequences.put(matchId, latestSequence);
        }
    }
}