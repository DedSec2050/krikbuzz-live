package com.krikbuzz.krikbuzz_live.match.notification.api;

import com.krikbuzz.krikbuzz_live.match.notification.api.dto.PushSubscriptionRequest;
import com.krikbuzz.krikbuzz_live.match.notification.service.PushSubscriptionService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notifications")
public class PushSubscriptionController {

    private final PushSubscriptionService subscriptionService;
    private final String vapidPublicKey;

    public PushSubscriptionController(
            PushSubscriptionService subscriptionService,
            @Value("${app.web-push.vapid-public-key:}")
            String vapidPublicKey
    ) {
        this.subscriptionService = subscriptionService;
        this.vapidPublicKey = vapidPublicKey;
    }

    @GetMapping("/vapid-public-key")
    public VapidPublicKeyResponse getVapidPublicKey() {
        if (vapidPublicKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Web Push is not configured"
            );
        }

        return new VapidPublicKeyResponse(vapidPublicKey);
    }

    @PostMapping("/push-subscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public void register(
            Authentication authentication,
            @Valid @RequestBody PushSubscriptionRequest request
    ) {
        subscriptionService.register(
                authentication.getName(),
                request
        );
    }

    @DeleteMapping("/push-subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication authentication,
            @RequestParam String endpoint
    ) {
        subscriptionService.delete(
                authentication.getName(),
                endpoint
        );
    }

    public record VapidPublicKeyResponse(String publicKey) {}
}