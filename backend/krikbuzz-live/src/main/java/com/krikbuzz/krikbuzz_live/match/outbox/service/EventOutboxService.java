package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventOutboxService {

    private final EventOutboxRepository eventOutboxRepository;

    public EventOutboxService(
            EventOutboxRepository eventOutboxRepository
    ) {
        this.eventOutboxRepository = eventOutboxRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public EventOutbox createBallRecordedEvent(Ball ball) {

        if (ball.getId() == null) {
            throw new IllegalArgumentException(
                    "Ball must be persisted before creating an outbox event"
            );
        }

        EventOutbox event = new EventOutbox(
                OutboxEventType.BALL_RECORDED,
                OutboxAggregateType.BALL,
                ball.getId(),
                ball.getMatch().getId(),
                ball.getSequenceNumber()
        );

        return eventOutboxRepository.save(event);
    }
}