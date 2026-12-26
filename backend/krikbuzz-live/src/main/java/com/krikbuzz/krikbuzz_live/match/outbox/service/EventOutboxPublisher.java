package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.websocket.service.RedisBallPublisher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class EventOutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(EventOutboxPublisher.class);

    private static final int BATCH_SIZE = 50;
    private static final long LEASE_SECONDS = 30;

    private final UUID workerId = UUID.randomUUID();

    private final EventOutboxClaimService claimService;
    private final EventOutboxStateService stateService;
    private final BallRepository ballRepository;
    private final RedisBallPublisher redisPublisher;

    public EventOutboxPublisher(
            EventOutboxClaimService claimService,
            EventOutboxStateService stateService,
            BallRepository ballRepository,
            RedisBallPublisher redisPublisher
    ) {
        this.claimService = claimService;
        this.stateService = stateService;
        this.ballRepository = ballRepository;
        this.redisPublisher = redisPublisher;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:250}")
    public void publishPendingEvents() {
        List<EventOutbox> events = claimService.claimBatch(
            workerId,
            BATCH_SIZE,
            LEASE_SECONDS,
            List.of(OutboxEventType.BALL_RECORDED)
        );

        for (EventOutbox event : events) {
            publishOne(event);
        }
    }

    private void publishOne(EventOutbox event) {
        try {
            if (event.getEventType() != OutboxEventType.BALL_RECORDED) {
                throw new IllegalStateException(
                        "Unsupported outbox event type: "
                                + event.getEventType()
                );
            }

            Ball ball = ballRepository.findById(event.getAggregateId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Ball not found for outbox event: "
                                    + event.getId()
                    ));

            BallResponse response = BallResponse.from(ball);

            redisPublisher.publish(response);

            stateService.markPublished(event.getId(), workerId);

        } catch (Exception exception) {
            log.error(
                    "Failed to publish outbox event {}",
                    event.getId(),
                    exception
            );

            try {
                stateService.recordFailure(
                        event.getId(),
                        workerId,
                        exception.getMessage() == null
                                ? exception.getClass().getSimpleName()
                                : exception.getMessage()
                );
            } catch (Exception stateException) {
                log.error(
                        "Failed to update outbox state for {}",
                        event.getId(),
                        stateException
                );
            }
        }
    }
}