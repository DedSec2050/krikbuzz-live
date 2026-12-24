package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EventOutboxClaimService {

    private final EventOutboxRepository repository;

    public EventOutboxClaimService(EventOutboxRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<EventOutbox> claimBatch(
            UUID workerId,
            int batchSize,
            long leaseSeconds
    ) {
        List<EventOutbox> events = repository.claimBatch(batchSize);

        Instant leaseExpiry = Instant.now().plusSeconds(leaseSeconds);

        for (EventOutbox event : events) {
            event.markProcessing(
                    workerId.toString(),
                    leaseExpiry
            );
        }

        return repository.saveAll(events);
    }
}