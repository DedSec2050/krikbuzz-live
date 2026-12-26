package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.match.notification.repository.PushSubscriptionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PushSubscriptionCleanupService {

    private final PushSubscriptionRepository repository;

    public PushSubscriptionCleanupService(
            PushSubscriptionRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public void deleteExpiredEndpoint(String endpoint) {
        repository.deleteByEndpoint(endpoint);
    }
}