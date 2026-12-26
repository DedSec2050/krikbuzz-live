package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxClaimService;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxStateService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class WicketNotificationOutboxWorker {

    private static final Logger log =
            LoggerFactory.getLogger(WicketNotificationOutboxWorker.class);

    private static final int BATCH_SIZE = 50;
    private static final long LEASE_SECONDS = 30;

    private final UUID workerId = UUID.randomUUID();

    private final EventOutboxClaimService claimService;
    private final EventOutboxStateService stateService;
    private final WicketNotificationFanoutService fanoutService;

    public WicketNotificationOutboxWorker(
            EventOutboxClaimService claimService,
            EventOutboxStateService stateService,
            WicketNotificationFanoutService fanoutService
    ) {
        this.claimService = claimService;
        this.stateService = stateService;
        this.fanoutService = fanoutService;
    }

    @Scheduled(
        fixedDelayString = "${app.web-push.fanout.poll-interval-ms:500}"
    )
    public void processPendingWicketEvents() {

        List<EventOutbox> events = claimService.claimBatch(
                workerId,
                BATCH_SIZE,
                LEASE_SECONDS,
                List.of(OutboxEventType.WICKET_RECORDED)
        );

        for (EventOutbox event : events) {
            processOne(event);
        }
    }

    private void processOne(EventOutbox event) {

        try {
            int created = fanoutService.createDeliveries(event.getId());

            boolean published = stateService.markPublished(
                    event.getId(),
                    workerId
            );

            if (published) {
                log.info(
                        "Processed wicket event {}. Created {} delivery records",
                        event.getId(),
                        created
                );
            }

        } catch (Exception exception) {

            log.error(
                    "Failed to fan out wicket event {}",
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
                        "Failed to update wicket outbox state for {}",
                        event.getId(),
                        stateException
                );
            }
        }
    }
}