package com.krikbuzz.krikbuzz_live.match.notification.repository;

import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDelivery;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PushNotificationDeliveryRepository
        extends JpaRepository<PushNotificationDelivery, UUID> {

    @Modifying
    @Query(value = """
        INSERT INTO push_notification_deliveries (
            id, outbox_event_id, subscription_id, status, attempts,
            next_attempt_at, created_at
        )
        SELECT
            gen_random_uuid(),
            eo.id,
            subscription.id,
            'PENDING',
            0,
            NOW(),
            NOW()
        FROM event_outbox eo
        JOIN match_notification_preferences preference
            ON preference.match_id = eo.match_id
        JOIN push_subscriptions subscription
            ON subscription.user_id = preference.user_id
        WHERE eo.id = :eventId
          AND eo.event_type = 'WICKET_RECORDED'
          AND preference.wickets_enabled = TRUE
        ON CONFLICT (outbox_event_id, subscription_id) DO NOTHING
        """, nativeQuery = true)
    int createPendingDeliveries(@Param("eventId") UUID eventId);

    @Query(value = """
        SELECT id
        FROM push_notification_deliveries
        WHERE (
            status = 'PENDING'
            AND next_attempt_at <= NOW()
        )
        OR (
            status = 'PROCESSING'
            AND locked_until < NOW()
        )
        ORDER BY created_at ASC, id ASC
        LIMIT :batchSize
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<UUID> claimableIds(@Param("batchSize") int batchSize);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT d
        FROM PushNotificationDelivery d
        WHERE d.id = :deliveryId
    """)
    Optional<PushNotificationDelivery> findByIdForUpdate(
            @Param("deliveryId") UUID deliveryId
    );
}