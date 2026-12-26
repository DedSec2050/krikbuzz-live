package com.krikbuzz.krikbuzz_live.match.notification.config;

import nl.martijndwars.webpush.PushService;

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.security.GeneralSecurityException;
import java.security.Security;

@Configuration
public class WebPushConfiguration {

    @Bean
    @ConditionalOnProperty(
            prefix = "app.web-push",
            name = "enabled",
            havingValue = "true"
    )
    public PushService pushService(
            @Value("${app.web-push.vapid-public-key}") String publicKey,
            @Value("${app.web-push.vapid-private-key}") String privateKey,
            @Value("${app.web-push.vapid-subject}") String subject
    ) throws GeneralSecurityException {

        if (publicKey.isBlank()
                || privateKey.isBlank()
                || subject.isBlank()) {
            throw new IllegalStateException(
                    "Web Push is enabled but VAPID configuration is incomplete"
            );
        }

        if (Security.getProvider(
                BouncyCastleProvider.PROVIDER_NAME
        ) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }

        return new PushService(
                publicKey,
                privateKey,
                subject
        );
    }
}