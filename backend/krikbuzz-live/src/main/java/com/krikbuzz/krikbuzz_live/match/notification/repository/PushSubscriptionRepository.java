
package com.krikbuzz.krikbuzz_live.match.notification.repository;

import com.krikbuzz.krikbuzz_live.match.notification.entity.PushSubscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PushSubscriptionRepository
        extends JpaRepository<PushSubscription, UUID> {

    Optional<PushSubscription> findByEndpoint(String endpoint);

    List<PushSubscription> findAllByUser_IdOrderByCreatedAtDesc(
            UUID userId
    );

    void deleteByEndpointAndUser_Id(String endpoint, UUID userId);

    void deleteByEndpoint(String endpoint);
}
