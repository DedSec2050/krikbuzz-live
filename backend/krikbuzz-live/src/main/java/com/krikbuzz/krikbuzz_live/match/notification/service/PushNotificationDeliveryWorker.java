
package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.notification.api.dto.PushNotificationClaim;

import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;

import org.apache.http.HttpResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        prefix = "app.web-push",
        name = "enabled",
        havingValue = "true"
)
public class PushNotificationDeliveryWorker {

    private static final Logger log =
            LoggerFactory.getLogger(PushNotificationDeliveryWorker.class);

    private static final int BATCH_SIZE = 5;
    private static final long LEASE_SECONDS = 120;

    private final UUID workerId = UUID.randomUUID();

    private final PushNotificationDeliveryClaimService claimService;
    private final PushNotificationDeliveryStateService stateService;
    private final PushSubscriptionCleanupService cleanupService;
    private final PushEndpointPolicy endpointPolicy;
    private final PushService pushService;

    private final String frontendUrl;

    public PushNotificationDeliveryWorker(
            PushNotificationDeliveryClaimService claimService,
            PushNotificationDeliveryStateService stateService,
            PushSubscriptionCleanupService cleanupService,
            PushEndpointPolicy endpointPolicy,
            PushService pushService,
            @Value("${app.web-push.frontend-url}") String frontendUrl
    ) {
        this.claimService = claimService;
        this.stateService = stateService;
        this.cleanupService = cleanupService;
        this.endpointPolicy = endpointPolicy;
        this.pushService = pushService;
        this.frontendUrl = frontendUrl;
    }

    @Scheduled(
            fixedDelayString =
                    "${app.web-push.delivery.poll-interval-ms:1000}"
    )
    public void processPendingDeliveries() {

        List<PushNotificationClaim> claims = claimService.claimBatch(
                workerId,
                BATCH_SIZE,
                LEASE_SECONDS
        );

        for (PushNotificationClaim claim : claims) {
            processOne(claim);
        }
    }

    private void processOne(PushNotificationClaim claim) {

        // Reject untrusted endpoints permanently.
        try {
            endpointPolicy.validate(claim.endpoint());
        } catch (IllegalArgumentException exception) {

            stateService.markFailed(
                    claim.deliveryId(),
                    workerId,
                    "Rejected push endpoint: " + exception.getMessage()
            );

            log.warn(
                    "Rejected push endpoint. Delivery={}",
                    claim.deliveryId()
            );

            return;
        }

        try {
            Notification notification = new Notification(
                    claim.endpoint(),
                    claim.p256dh(),
                    claim.auth(),
                    createPayload(claim)
            );

            HttpResponse response = pushService.send(notification);

            int status = response.getStatusLine().getStatusCode();

            // Successful delivery.
            if (status >= 200 && status < 300) {

                stateService.markSent(
                        claim.deliveryId(),
                        workerId
                );

                log.debug(
                        "Push notification sent. Delivery={}, status={}",
                        claim.deliveryId(),
                        status
                );

                return;
            }

            String error = "Push provider returned HTTP " + status;

            // Subscription has expired or is no longer valid.
            if (status == 404 || status == 410) {

                cleanupService.deleteExpiredEndpoint(claim.endpoint());

                stateService.markFailed(
                        claim.deliveryId(),
                        workerId,
                        error
                );

                log.info(
                        "Removed expired push subscription. Delivery={}",
                        claim.deliveryId()
                );

                return;
            }

            // Permanent client-side errors, except rate limiting.
            if (status >= 400 && status < 500 && status != 429) {

                stateService.markFailed(
                        claim.deliveryId(),
                        workerId,
                        error
                );

                log.error(
                        "Permanent push failure. Delivery={}, status={}",
                        claim.deliveryId(),
                        status
                );

                return;
            }

            // Retry rate limits and server-side errors.
            stateService.recordFailure(
                    claim.deliveryId(),
                    workerId,
                    error
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            recordFailure(
                    claim,
                    "Push request interrupted"
            );

        } catch (Exception exception) {

            log.error(
                    "Push delivery failed. Delivery={}",
                    claim.deliveryId(),
                    exception
            );

            recordFailure(
                    claim,
                    exception.getMessage() == null
                            ? exception.getClass().getSimpleName()
                            : exception.getMessage()
            );
        }
    }

    private void recordFailure(
            PushNotificationClaim claim,
            String error
    ) {
        try {
            stateService.recordFailure(
                    claim.deliveryId(),
                    workerId,
                    error
            );
        } catch (Exception exception) {

            log.error(
                    "Could not update failed delivery {}",
                    claim.deliveryId(),
                    exception
            );
        }
    }

    private byte[] createPayload(PushNotificationClaim claim) {

        String matchId = claim.matchId().toString();

        String normalizedFrontendUrl = frontendUrl.replaceAll("/+$", "");

        String payload = """
                {
                  "title": "Wicket!",
                  "body": "A wicket has fallen in the match.",
                  "tag": "krikbuzz-match-%s",
                  "data": {
                    "matchId": "%s",
                    "sequenceNumber": %d,
                    "url": "%s/?matchId=%s"
                  }
                }
                """.formatted(
                matchId,
                matchId,
                claim.sequenceNumber(),
                normalizedFrontendUrl,
                matchId
        );

        return payload.getBytes(StandardCharsets.UTF_8);
    }
}
