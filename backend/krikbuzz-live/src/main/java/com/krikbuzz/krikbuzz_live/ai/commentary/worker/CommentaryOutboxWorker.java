
package com.krikbuzz.krikbuzz_live.ai.commentary.worker;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryPersistenceService;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryAvailability;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.BallCommentaryProcessor;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxClaimService;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxStateService;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        prefix = "app.ai.commentary",
        name = "enabled",
        havingValue = "true"
)
public class CommentaryOutboxWorker {

    private static final Logger log =
            LoggerFactory.getLogger(CommentaryOutboxWorker.class);

    private static final int BATCH_SIZE = 5;
    private static final long LEASE_SECONDS = 120;

    private static final UUID WORKER_ID = UUID.randomUUID();

    private final EventOutboxClaimService claimService;
    private final EventOutboxStateService stateService;
    private final BallRepository ballRepository;
    private final BallCommentaryProcessor commentaryProcessor;
    private final AiCommentaryPersistenceService persistenceService;
    private final AiCommentaryAvailability commentaryAvailability;
    private final AiCircuitBreaker circuitBreaker;

    public CommentaryOutboxWorker(
            EventOutboxClaimService claimService,
            EventOutboxStateService stateService,
            BallRepository ballRepository,
            BallCommentaryProcessor commentaryProcessor,
            AiCommentaryPersistenceService persistenceService,
            AiCommentaryAvailability commentaryAvailability,
            AiCircuitBreaker circuitBreaker
    ) {
        this.claimService = claimService;
        this.stateService = stateService;
        this.ballRepository = ballRepository;
        this.commentaryProcessor = commentaryProcessor;
        this.persistenceService = persistenceService;
        this.commentaryAvailability = commentaryAvailability;
        this.circuitBreaker = circuitBreaker;
    }

    @Scheduled(
            fixedDelayString =
                    "${app.ai.commentary.worker.poll-interval-ms:250}"
    )
    public void processPendingCommentary() {

        List<EventOutbox> events = claimService.claimBatch(
                WORKER_ID,
                BATCH_SIZE,
                LEASE_SECONDS,
                List.of(OutboxEventType.COMMENTARY_REQUESTED)
        );

        for (EventOutbox event : events) {
            processOne(event);
        }
    }

    private void processOne(EventOutbox event) {

        try {

            Ball ball = ballRepository.findById(event.getAggregateId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Ball not found for commentary event: "
                                    + event.getId()
                    ));

            if (!ball.getMatch().getId().equals(event.getMatchId())
                    || ball.getSequenceNumber() != event.getSequenceNumber()) {
                throw new IllegalStateException(
                        "Commentary event does not match its ball"
                );
            }

            BallResponse ballResponse = BallResponse.from(ball);

            String generatedCommentary;
            try {
                if (commentaryProcessor.usesAi()) {
                    generatedCommentary = circuitBreaker.execute(
                            () -> commentaryProcessor.generate(ballResponse)
                    );
                    commentaryAvailability.markAvailable();
                } else {
                    generatedCommentary = commentaryProcessor.generate(ballResponse);
                }
            } catch (RuntimeException exception) {
                if (commentaryProcessor.usesAi()) {
                    commentaryAvailability.markUnavailable();
                }
                throw exception;
            }

            var result = persistenceService.complete(
				event.getId(),
				WORKER_ID,
				event.getMatchId(),
				event.getAggregateId(),
				event.getSequenceNumber(),
				generatedCommentary,
                commentaryProcessor.provider(),
                commentaryProcessor.deployment()
			);

			if (!result.completed()) {
				log.warn(
						"Worker {} no longer owns commentary event {}",
						WORKER_ID,
						event.getId()
				);
				return;
			}

			log.info(
					"Commentary completed for match {} sequence {}",
					result.commentary().matchId(),
					result.commentary().sequence()
			);

        	} catch (Exception exception) {

            log.error(
                    "Commentary processing failed for event {}",
                    event.getId(),
                    exception
            );

            try {

                boolean updated = stateService.recordFailure(
                        event.getId(),
                        WORKER_ID,
                        exception.getMessage() == null
                                ? exception.getClass().getSimpleName()
                                : exception.getMessage()
                );

                if (!updated) {
                    log.warn(
                            "Worker {} no longer owns failed event {}",
                            WORKER_ID,
                            event.getId()
                    );
                }

            } catch (Exception stateException) {

                log.error(
                        "Could not update failure state for event {}",
                        event.getId(),
                        stateException
                );
            }
        }
    }
}
