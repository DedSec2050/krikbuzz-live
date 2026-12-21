
package com.krikbuzz.krikbuzz_live.match.repository;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BallRepository extends JpaRepository<Ball, UUID> {

    List<Ball> findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
            UUID matchId,
            long sequenceNumber
    );

    Optional<Ball> findTopByMatch_IdOrderBySequenceNumberDesc(
            UUID matchId
    );

    List<Ball> findByInnings_IdOrderBySequenceNumberAsc(
            UUID inningsId
    );

    boolean existsByMatch_IdAndSequenceNumber(
            UUID matchId,
            long sequenceNumber
    );
}
