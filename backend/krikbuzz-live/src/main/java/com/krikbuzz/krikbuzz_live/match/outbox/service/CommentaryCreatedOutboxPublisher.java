
package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.ai.commentary.repository.AiCommentaryRepository;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.websocket.service.RedisCommentaryPublisher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class CommentaryCreatedOutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(CommentaryCreatedOutboxPublisher.class);

    private static final int BATCH_SIZE = 50;
    private static final long LEASE_SECONDS = 30;

    private final UUID workerId = UUID.randomUUID();

    private final EventOutboxClaimService claimService;
    private final EventOutboxStateService stateService;
    private final AiCommentaryRepository commentaryRepository;
    private final RedisCommentaryPublisher redisPublisher;

    public CommentaryCreatedOutboxPublisher(
            EventOutboxClaimService claimService,
            EventOutboxStateService stateService,
            AiCommentaryRepository commentaryRepository,
            RedisCommentaryPublisher redisPublisher
    ) {
        this.claimService = claimService;
        this.stateService = stateService;
        this.commentaryRepository = commentaryRepository;
        this.redisPublisher = redisPublisher;
    }

    @Scheduled(
            fixedDelayString = "${app.ai.commentary.delivery.poll-interval-ms:250}"
    )
    public void publishPendingCommentary() {

        List<EventOutbox> events = claimService.claimBatch(
                workerId,
                BATCH_SIZE,
                LEASE_SECONDS,
                List.of(OutboxEventType.COMMENTARY_CREATED)
        );

        for (EventOutbox event : events) {
            publishOne(event);
        }
    }

    private void publishOne(EventOutbox event) {
        try {
            if (event.getEventType() != OutboxEventType.COMMENTARY_CREATED
                    || event.getAggregateType() != OutboxAggregateType.AI_COMMENTARY) {
                throw new IllegalStateException(
                        "Unsupported commentary outbox event: " + event.getId()
                );
            }

            var commentary = commentaryRepository
                    .findWithRelationsById(event.getAggregateId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Commentary not found for event: " + event.getId()
                    ));

            AiCommentaryResponse response =
                    AiCommentaryResponse.from(commentary);

            if (!response.matchId().equals(event.getMatchId())
                    || response.sequence() != event.getSequenceNumber()) {
                throw new IllegalStateException(
                        "Commentary does not match outbox event: " + event.getId()
                );
            }

            redisPublisher.publish(
                    AiCommentaryWebSocketMessage.from(response)
            );

            boolean published = stateService.markPublished(
                    event.getId(),
                    workerId
            );

            if (!published) {
                log.warn(
                        "Worker {} no longer owns commentary event {}",
                        workerId,
                        event.getId()
                );
                return;
            }

            log.info(
                    "Published commentary {} for match {} sequence {}",
                    response.id(),
                    response.matchId(),
                    response.sequence()
            );

        } catch (Exception exception) {
            log.error(
                    "Failed to publish commentary outbox event {}",
                    event.getId(),
                    exception
            );

            try {
                boolean updated = stateService.recordFailure(
                        event.getId(),
                        workerId,
                        exception.getMessage() == null
                                ? exception.getClass().getSimpleName()
                                : exception.getMessage()
                );

                if (!updated) {
                    log.warn(
                            "Worker {} no longer owns failed commentary event {}",
                            workerId,
                            event.getId()
                    );
                }

            } catch (Exception stateException) {
                log.error(
                        "Failed to update commentary outbox state {}",
                        event.getId(),
                        stateException
                );
            }
        }
    }
}
