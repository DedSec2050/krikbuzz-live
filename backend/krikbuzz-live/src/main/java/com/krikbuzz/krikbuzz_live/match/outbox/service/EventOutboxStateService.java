
package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventStatus;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class EventOutboxStateService {

    private static final int MAX_ATTEMPTS = 10;

    private final EventOutboxRepository repository;

    public EventOutboxStateService(EventOutboxRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public boolean markPublished(UUID eventId, UUID workerId) {

        EventOutbox event = getOwnedEvent(eventId, workerId);

        if (event == null) {
            return false;
        }

        event.markPublished();
        return true;
    }

    @Transactional
    public boolean recordFailure(
            UUID eventId,
            UUID workerId,
            String error
    ) {

        EventOutbox event = getOwnedEvent(eventId, workerId);

        if (event == null) {
            return false;
        }

        if (event.getAttempts() >= MAX_ATTEMPTS) {
            event.markFailed(error);
            return true;
        }

        long exponent = Math.min(event.getAttempts(), 6);
        long delaySeconds = Math.min(60, 1L << exponent);

        event.scheduleRetry(
                Instant.now().plusSeconds(delaySeconds),
                error
        );

        return true;
    }

    private EventOutbox getOwnedEvent(
            UUID eventId,
            UUID workerId
    ) {

        EventOutbox event = repository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new IllegalStateException(
                        "Outbox event not found: " + eventId
                ));

        boolean owned =
                event.getStatus() == OutboxEventStatus.PROCESSING
                && workerId.toString().equals(event.getLockedBy());

        return owned ? event : null;
    }
}
