package com.krikbuzz.krikbuzz_live.prediction.repository;

import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PredictionRepository
        extends JpaRepository<Prediction, UUID> {

    boolean existsByUser_IdAndMatch_IdAndInnings_IdAndOverNumber(
            UUID userId,
            UUID matchId,
            UUID inningsId,
            int overNumber
    );

    List<Prediction> findByMatch_IdAndInnings_IdAndOverNumber(
            UUID matchId,
            UUID inningsId,
            int overNumber
    );

    List<Prediction> findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
            UUID matchId,
            UUID inningsId,
            int overNumber,
            PredictionStatus status
    );


	@Query("""
		SELECT
			p.user.id AS userId,
			p.user.name AS userName,
			SUM(p.points) AS totalPoints,
			COUNT(p.id) AS predictionsScored
		FROM Prediction p
		WHERE p.match.id = :matchId
		AND p.status = :status
		GROUP BY p.user.id, p.user.name
		ORDER BY SUM(p.points) DESC, p.user.name ASC
		""")
	List<LeaderboardProjection> findLeaderboard(
			@Param("matchId") UUID matchId,
			@Param("status") PredictionStatus status
	);

}