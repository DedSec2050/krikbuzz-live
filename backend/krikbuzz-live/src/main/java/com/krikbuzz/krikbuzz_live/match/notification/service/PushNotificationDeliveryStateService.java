package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDelivery;
import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDeliveryStatus;
import com.krikbuzz.krikbuzz_live.match.notification.repository.PushNotificationDeliveryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class PushNotificationDeliveryStateService {

    private static final int MAX_ATTEMPTS = 10;

    private final PushNotificationDeliveryRepository repository;

    public PushNotificationDeliveryStateService(
            PushNotificationDeliveryRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public boolean markSent(UUID deliveryId, UUID workerId) {
        PushNotificationDelivery delivery =
                getOwnedDelivery(deliveryId, workerId);

        if (delivery == null) {
            return false;
        }

        delivery.markSent();
        return true;
    }

    @Transactional
    public boolean recordFailure(
            UUID deliveryId,
            UUID workerId,
            String error
    ) {
        PushNotificationDelivery delivery =
                getOwnedDelivery(deliveryId, workerId);

        if (delivery == null) {
            return false;
        }

        if (delivery.getAttempts() >= MAX_ATTEMPTS) {
            delivery.markFailed(error);
            return true;
        }

        long exponent = Math.min(delivery.getAttempts() - 1L, 6L);
        long delaySeconds = Math.min(60L, 1L << exponent);

        delivery.scheduleRetry(
                Instant.now().plusSeconds(delaySeconds),
                error
        );

        return true;
    }

    private PushNotificationDelivery getOwnedDelivery(
            UUID deliveryId,
            UUID workerId
    ) {
        PushNotificationDelivery delivery =
                repository.findByIdForUpdate(deliveryId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Delivery not found: " + deliveryId
                        ));

        boolean owned =
                delivery.getStatus()
                        == PushNotificationDeliveryStatus.PROCESSING
                && workerId.toString().equals(delivery.getLockedBy());

        return owned ? delivery : null;
    }

    @Transactional
	public boolean markFailed(
			UUID deliveryId,
			UUID workerId,
			String error
	) {
		PushNotificationDelivery delivery =
				getOwnedDelivery(deliveryId, workerId);

		if (delivery == null) {
			return false;
		}

		delivery.markFailed(error);
		return true;
	}
}