
package com.krikbuzz.krikbuzz_live.match.repository;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    boolean existsByInnings_IdAndOverNumber(
		UUID inningsId,
		int overNumber
    );

	@Query("""
    SELECT COALESCE(SUM(b.totalRuns), 0)
		FROM Ball b
		WHERE b.innings.id = :inningsId
		AND b.overNumber = :overNumber
		""")
	Long calculateRunsInOver(
			@Param("inningsId") UUID inningsId,
			@Param("overNumber") int overNumber
	);

	List<Ball> findTop30ByMatch_IdOrderBySequenceNumberDesc(
			UUID matchId
	);
}
