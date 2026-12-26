package com.krikbuzz.krikbuzz_live.match.outbox.repository;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventOutboxRepository
        extends JpaRepository<EventOutbox, UUID> {

    List<EventOutbox> findByMatchIdOrderByCreatedAtAsc(UUID matchId);

    long countByMatchId(UUID matchId);

    @Query(value = """
        SELECT *
        FROM event_outbox
        WHERE event_type IN (:eventTypes)
        AND (
            (
                status = 'PENDING'
                AND next_attempt_at <= NOW()
            )
            OR (
                status = 'PROCESSING'
                AND locked_until < NOW()
            )
        )
        ORDER BY created_at ASC, id ASC
        LIMIT :batchSize
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<EventOutbox> claimBatch(
            @Param("batchSize") int batchSize,
            @Param("eventTypes") List<String> eventTypes
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT e
        FROM EventOutbox e
        WHERE e.id = :eventId
    """)
    Optional<EventOutbox> findByIdForUpdate(
            @Param("eventId") UUID eventId
    );

    boolean existsByEventTypeAndAggregateTypeAndAggregateId(
            OutboxEventType eventType,
            OutboxAggregateType aggregateType,
            UUID aggregateId
    );
}