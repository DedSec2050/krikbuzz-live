package com.krikbuzz.krikbuzz_live.ai.commentary.repository;

import com.krikbuzz.krikbuzz_live.ai.commentary.entity.AiCommentary;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiCommentaryRepository
        extends JpaRepository<AiCommentary, UUID> {

    Optional<AiCommentary> findByBall_Id(UUID ballId);

    @Modifying
    @Query(value = """
            INSERT INTO ai_commentary (
                id,
                match_id,
                ball_id,
                commentary_text,
                provider,
                deployment,
                created_at
            )
            SELECT
                gen_random_uuid(),
                :matchId,
                :ballId,
                :commentaryText,
                :provider,
                :deployment,
                CURRENT_TIMESTAMP
            WHERE EXISTS (
                SELECT 1
                FROM balls
                WHERE id = :ballId
                  AND match_id = :matchId
            )
            ON CONFLICT (ball_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("matchId") UUID matchId,
            @Param("ballId") UUID ballId,
            @Param("commentaryText") String commentaryText,
            @Param("provider") String provider,
            @Param("deployment") String deployment
    );



    @Query("""
        SELECT c
        FROM AiCommentary c
        JOIN FETCH c.match
        JOIN FETCH c.ball
        WHERE c.id = :commentaryId
        """)
    Optional<AiCommentary> findWithRelationsById(
            @Param("commentaryId") UUID commentaryId
    );


    @Query("""
        SELECT c
        FROM AiCommentary c
        JOIN FETCH c.match
        JOIN FETCH c.ball
        WHERE c.match.id = :matchId
        AND c.ball.sequenceNumber > :since
        ORDER BY c.ball.sequenceNumber ASC
        """)
    List<AiCommentary> findAfterSequence(
            @Param("matchId") UUID matchId,
            @Param("since") long since,
            Pageable pageable
    );

}