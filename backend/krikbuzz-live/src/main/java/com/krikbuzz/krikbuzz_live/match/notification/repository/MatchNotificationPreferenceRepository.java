
package com.krikbuzz.krikbuzz_live.match.notification.repository;

import com.krikbuzz.krikbuzz_live.match.notification.entity.MatchNotificationPreference;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchNotificationPreferenceRepository
        extends JpaRepository<MatchNotificationPreference, UUID> {

    Optional<MatchNotificationPreference> findByUser_IdAndMatch_Id(
            UUID userId,
            UUID matchId
    );

    List<MatchNotificationPreference> findAllByMatch_IdAndWicketsEnabledTrue(
            UUID matchId
    );
}
