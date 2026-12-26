package com.krikbuzz.krikbuzz_live.match.notification.api.dto;

import java.util.UUID;

public record PushNotificationClaim(
        UUID deliveryId,
        UUID matchId,
        long sequenceNumber,
        String endpoint,
        String p256dh,
        String auth,
        int attempts
) {
}