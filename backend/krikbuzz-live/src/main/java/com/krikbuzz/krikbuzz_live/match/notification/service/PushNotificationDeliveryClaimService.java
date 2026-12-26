package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.notification.api.dto.PushNotificationClaim;
import com.krikbuzz.krikbuzz_live.match.notification.entity.PushNotificationDelivery;
import com.krikbuzz.krikbuzz_live.match.notification.repository.PushNotificationDeliveryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class PushNotificationDeliveryClaimService {

    private final PushNotificationDeliveryRepository repository;

    public PushNotificationDeliveryClaimService(
            PushNotificationDeliveryRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public List<PushNotificationClaim> claimBatch(
            UUID workerId,
            int batchSize,
            long leaseSeconds
    ) {
        if (workerId == null) {
            throw new IllegalArgumentException("Worker ID is required");
        }

        if (batchSize <= 0 || leaseSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Batch size and lease duration must be positive"
            );
        }

        List<UUID> ids = repository.claimableIds(batchSize);

        Instant leaseExpiry = Instant.now().plusSeconds(leaseSeconds);

        List<PushNotificationClaim> claims = new ArrayList<>();

        for (UUID id : ids) {
            PushNotificationDelivery delivery = repository.findById(id)
                    .orElseThrow(() -> new IllegalStateException(
                            "Claimed delivery disappeared: " + id
                    ));

            delivery.markProcessing(
                    workerId.toString(),
                    leaseExpiry
            );

            var subscription = delivery.getSubscription();
            var outboxEvent = delivery.getOutboxEvent();

            claims.add(new PushNotificationClaim(
                    delivery.getId(),
                    outboxEvent.getMatchId(),
                    outboxEvent.getSequenceNumber(),
                    subscription.getEndpoint(),
                    subscription.getP256dh(),
                    subscription.getAuth(),
                    delivery.getAttempts()
            ));
        }

        return claims;
    }
}