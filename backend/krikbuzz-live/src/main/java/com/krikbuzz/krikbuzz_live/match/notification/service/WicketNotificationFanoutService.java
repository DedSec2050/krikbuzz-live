package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.notification.repository.PushNotificationDeliveryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class WicketNotificationFanoutService {

    private final PushNotificationDeliveryRepository deliveryRepository;

    public WicketNotificationFanoutService(
            PushNotificationDeliveryRepository deliveryRepository
    ) {
        this.deliveryRepository = deliveryRepository;
    }

    @Transactional
    public int createDeliveries(UUID outboxEventId) {
        return deliveryRepository.createPendingDeliveries(outboxEventId);
    }
}