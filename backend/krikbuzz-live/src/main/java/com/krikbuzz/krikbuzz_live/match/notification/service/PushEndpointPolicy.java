package com.krikbuzz.krikbuzz_live.match.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Locale;

@Component
public class PushEndpointPolicy {

    private final List<String> allowedHostSuffixes;

    public PushEndpointPolicy(
            @Value("${app.web-push.allowed-host-suffixes:fcm.googleapis.com,push.services.mozilla.com,notify.windows.com,web.push.apple.com}")
            List<String> allowedHostSuffixes
    ) {
        this.allowedHostSuffixes = allowedHostSuffixes.stream()
                .map(host -> host.toLowerCase(Locale.ROOT).trim())
                .filter(host -> !host.isBlank())
                .toList();
    }

    public void validate(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || host == null
                    || uri.getUserInfo() != null
                    || uri.getFragment() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                throw new IllegalArgumentException();
            }

            String normalizedHost = host.toLowerCase(Locale.ROOT);

            boolean allowed = allowedHostSuffixes.stream()
                    .anyMatch(suffix ->
                            normalizedHost.equals(suffix)
                            || normalizedHost.endsWith("." + suffix)
                    );

            if (!allowed) {
                throw new IllegalArgumentException();
            }

        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Untrusted push subscription endpoint",
                    exception
            );
        }
    }
}