package com.krikbuzz.krikbuzz_live.match.notification.repository;

import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDelivery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface PushNotificationDeliveryRepository
        extends JpaRepository<PushNotificationDelivery, UUID> {

    @Modifying
    @Query(value = """
        INSERT INTO push_notification_deliveries (
            id,
            outbox_event_id,
            subscription_id,
            status,
            attempts,
            next_attempt_at,
            created_at
        )
        SELECT
            gen_random_uuid(),
            event.id,
            subscription.id,
            'PENDING',
            0,
            NOW(),
            NOW()
        FROM event_outbox event
        JOIN match_notification_preferences preference
            ON preference.match_id = event.match_id
        JOIN push_subscriptions subscription
            ON subscription.user_id = preference.user_id
        WHERE event.id = :eventId
          AND event.event_type = 'WICKET_RECORDED'
          AND preference.wickets_enabled = TRUE
        ON CONFLICT (outbox_event_id, subscription_id)
        DO NOTHING
        """, nativeQuery = true)
    int createPendingDeliveries(
            @Param("eventId") UUID eventId
    );
}