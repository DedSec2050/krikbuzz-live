package com.krikbuzz.krikbuzz_live.match.notification.entity;

import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "push_notification_deliveries",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_push_delivery_event_subscription",
            columnNames = {"outbox_event_id", "subscription_id"}
        )
    }
)
public class PushNotificationDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "outbox_event_id", nullable = false)
    private EventOutbox outboxEvent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private PushSubscription subscription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PushNotificationDeliveryStatus status =
            PushNotificationDeliveryStatus.PENDING;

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

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected PushNotificationDelivery() {
    }

    public PushNotificationDelivery(
            EventOutbox outboxEvent,
            PushSubscription subscription
    ) {
        this.outboxEvent = outboxEvent;
        this.subscription = subscription;
        this.status = PushNotificationDeliveryStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public EventOutbox getOutboxEvent() {
        return outboxEvent;
    }

    public PushSubscription getSubscription() {
        return subscription;
    }

    public PushNotificationDeliveryStatus getStatus() {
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

    public Instant getSentAt() {
        return sentAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void markProcessing(String workerId, Instant leaseExpiry) {
        this.status = PushNotificationDeliveryStatus.PROCESSING;
        this.lockedBy = workerId;
        this.lockedUntil = leaseExpiry;
        this.attempts++;
    }

    public void markSent() {
        this.status = PushNotificationDeliveryStatus.SENT;
        this.sentAt = Instant.now();
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = null;
    }

    public void scheduleRetry(Instant nextAttemptAt, String error) {
        this.status = PushNotificationDeliveryStatus.PENDING;
        this.nextAttemptAt = nextAttemptAt;
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = error;
    }

    public void markFailed(String error) {
        this.status = PushNotificationDeliveryStatus.FAILED;
        this.lockedBy = null;
        this.lockedUntil = null;
        this.lastError = error;
    }
}