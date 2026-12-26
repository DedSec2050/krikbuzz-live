package com.krikbuzz.krikbuzz_live.match.outbox.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "event_outbox",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_event_outbox_event_aggregate",
            columnNames = {
                "event_type",
                "aggregate_type",
                "aggregate_id"
            }
        )
    }
)
public class EventOutbox {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private OutboxEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregate_type", nullable = false, length = 50)
    private OutboxAggregateType aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "match_id", nullable = false)
    private UUID matchId;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxEventStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "locked_by", length = 150)
    private String lockedBy;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected EventOutbox() {
    }

    public EventOutbox(
            OutboxEventType eventType,
            OutboxAggregateType aggregateType,
            UUID aggregateId,
            UUID matchId,
            long sequenceNumber
    ) {
        if (sequenceNumber <= 0) {
            throw new IllegalArgumentException(
                    "Sequence number must be positive"
            );
        }

        this.eventType = eventType;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.matchId = matchId;
        this.sequenceNumber = sequenceNumber;

        this.status = OutboxEventStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public void markProcessing(
            String workerId,
            Instant leaseExpiry
    ) {
        this.status = OutboxEventStatus.PROCESSING;
        this.lockedBy = workerId;
        this.lockedUntil = leaseExpiry;
        this.attempts++;
    }

    public void markPublished() {
        this.status = OutboxEventStatus.PUBLISHED;
        this.publishedAt = Instant.now();
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = null;
    }

    public void scheduleRetry(
            Instant nextAttemptAt,
            String error
    ) {
        this.status = OutboxEventStatus.PENDING;
        this.nextAttemptAt = nextAttemptAt;
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = error;
    }

    public void markFailed(String error) {
        this.status = OutboxEventStatus.FAILED;
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = error;
    }

    public UUID getId() {
        return id;
    }

    public OutboxEventType getEventType() {
        return eventType;
    }

    public OutboxAggregateType getAggregateType() {
        return aggregateType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public UUID getMatchId() {
        return matchId;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public OutboxEventStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLockedBy() {
        return lockedBy;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public String getLastError() {
        return lastError;
    }
}