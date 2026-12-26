package com.krikbuzz.krikbuzz_live.match.notification.repository;

import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDelivery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PushNotificationDeliveryRepository
        extends JpaRepository<PushNotificationDelivery, UUID> {
}