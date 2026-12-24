
package com.krikbuzz.krikbuzz_live.match.repository;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InningsRepository extends JpaRepository<Innings, UUID> {

    List<Innings> findByMatch_IdOrderByInningsNumberAsc(UUID matchId);

    Optional<Innings> findByMatch_IdAndInningsNumber(
            UUID matchId,
            int inningsNumber
    );

    boolean existsByMatch_IdAndInningsNumber(
            UUID matchId,
            int inningsNumber
    );

    @Query("""
			SELECT i
			FROM Innings i
			JOIN FETCH i.match
			WHERE i.match.id IN :matchIds
			ORDER BY i.match.id ASC, i.inningsNumber ASC
			""")
	List<Innings> findAllByMatchIds(
			@Param("matchIds") Collection<UUID> matchIds
	);

}
