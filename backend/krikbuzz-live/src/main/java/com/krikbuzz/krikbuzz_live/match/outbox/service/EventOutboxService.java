package com.krikbuzz.krikbuzz_live.match.outbox.service;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventOutboxService {

    private final EventOutboxRepository eventOutboxRepository;
    private final boolean commentaryEnabled;

    public EventOutboxService(
            EventOutboxRepository eventOutboxRepository,
            @Value("${app.ai.commentary.enabled:true}")
        boolean commentaryEnabled
    ) {
        this.eventOutboxRepository = eventOutboxRepository;
        this.commentaryEnabled = commentaryEnabled;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void createCommentaryRequestedEvent(Ball ball) {

        if (!commentaryEnabled) {
            return;
        }

        if (ball.getId() == null) {
            throw new IllegalArgumentException(
                    "Ball must be persisted before creating a commentary request"
            );
        }

        EventOutbox event = new EventOutbox(
                OutboxEventType.COMMENTARY_REQUESTED,
                OutboxAggregateType.BALL,
                ball.getId(),
                ball.getMatch().getId(),
                ball.getSequenceNumber()
        );

        eventOutboxRepository.save(event);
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

    @Transactional(propagation = Propagation.MANDATORY)
    public void createCommentaryCreatedEvent(
            UUID commentaryId,
            UUID matchId,
            long sequenceNumber
    ) {

        boolean alreadyExists =
                eventOutboxRepository
                        .existsByEventTypeAndAggregateTypeAndAggregateId(
                                OutboxEventType.COMMENTARY_CREATED,
                                OutboxAggregateType.AI_COMMENTARY,
                                commentaryId
                        );

        if (alreadyExists) {
            return;
        }

        EventOutbox event = new EventOutbox(
                OutboxEventType.COMMENTARY_CREATED,
                OutboxAggregateType.AI_COMMENTARY,
                commentaryId,
                matchId,
                sequenceNumber
        );

        eventOutboxRepository.save(event);
    }

   @Transactional(propagation = Propagation.MANDATORY)
    public void createWicketRecordedEvent(Ball ball) {

        if (!ball.isWicket()) {
            return;
        }

        if (ball.getId() == null) {
            throw new IllegalArgumentException(
                    "Ball must be persisted before creating a wicket event"
            );
        }

        EventOutbox event = new EventOutbox(
                OutboxEventType.WICKET_RECORDED,
                OutboxAggregateType.BALL,
                ball.getId(),
                ball.getMatch().getId(),
                ball.getSequenceNumber()
        );

        eventOutboxRepository.save(event);
    }

    
}