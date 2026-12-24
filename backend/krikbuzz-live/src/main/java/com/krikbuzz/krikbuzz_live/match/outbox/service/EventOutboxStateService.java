package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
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
    public void markPublished(UUID eventId) {
        EventOutbox event = getEvent(eventId);
        event.markPublished();
    }

    @Transactional
    public void recordFailure(UUID eventId, String error) {
        EventOutbox event = getEvent(eventId);

        if (event.getAttempts() >= MAX_ATTEMPTS) {
            event.markFailed(error);
            return;
        }

        long exponent = Math.min(event.getAttempts(), 6);
        long delaySeconds = Math.min(60, 1L << exponent);

        event.scheduleRetry(
                Instant.now().plusSeconds(delaySeconds),
                error
        );
    }

    private EventOutbox getEvent(UUID eventId) {
        return repository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException(
                        "Outbox event not found: " + eventId
                ));
    }
}