package com.krikbuzz.krikbuzz_live.ai.commentary.event;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryPersistenceService;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.BallCommentaryProcessor;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;
import com.krikbuzz.krikbuzz_live.websocket.event.BallRecordedEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.commentary.legacy-async", // Replacing the older inmemory async processing with outbox pattern.
        name = "enabled",
        havingValue = "true"
)
public class BallCommentaryListener {

    private static final Logger log =
            LoggerFactory.getLogger(BallCommentaryListener.class);

    private final BallCommentaryProcessor commentaryProcessor;
    private final AiCommentaryPersistenceService persistenceService;
    private final AiCircuitBreaker circuitBreaker;

    public BallCommentaryListener(
            BallCommentaryProcessor commentaryProcessor,
            AiCommentaryPersistenceService persistenceService,
            AiCircuitBreaker circuitBreaker
    ) {
        this.commentaryProcessor = commentaryProcessor;
        this.persistenceService = persistenceService;
        this.circuitBreaker = circuitBreaker;
    }

    @Async("commentaryTaskExecutor")
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallRecorded(BallRecordedEvent event) {

        var ball = event.ball();

        try {

            String generatedCommentary = commentaryProcessor.usesAi()
                    ? circuitBreaker.execute(() -> commentaryProcessor.generate(ball))
                    : commentaryProcessor.generate(ball);

            var saved = persistenceService.persist(
                    ball.matchId(),
                    ball.id(),
                    generatedCommentary
            );

            log.info(
                    "Commentary persisted for match {} ball {} with id {}",
                    saved.matchId(),
                    saved.sequence(),
                    saved.id()
            );

        } catch (Exception exception) {

            log.error(
                    "AI commentary processing failed for match {} ball {}",
                    ball.matchId(),
                    ball.seq(),
                    exception
            );
        }
    }
}