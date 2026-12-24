package com.krikbuzz.krikbuzz_live.match.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallsResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.InningsScoreResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.MatchResponse;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;

import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MatchQueryService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScoreCalculator scoreCalculator;

    public MatchQueryService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScoreCalculator scoreCalculator
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scoreCalculator = scoreCalculator;
    }

    @Transactional(readOnly = true)
	public List<MatchResponse> getMatches() {

		List<Match> matches =
				matchRepository.findAllByOrderByCreatedAtDesc();

		if (matches.isEmpty()) {
			return List.of();
		}

		List<UUID> matchIds = matches.stream()
				.map(Match::getId)
				.toList();

		Map<UUID, List<Innings>> inningsByMatchId =
				inningsRepository.findAllByMatchIds(matchIds)
						.stream()
						.collect(Collectors.groupingBy(
								innings -> innings.getMatch().getId(),
								LinkedHashMap::new,
								Collectors.toList()
						));

		return matches.stream()
				.map(match -> toMatchResponse(
						match,
						inningsByMatchId.getOrDefault(
								match.getId(),
								List.of()
						)
				))
				.toList();
	}

    @Transactional(readOnly = true)
    public BallsResponse getBalls(UUID matchId, long since) {

        if (since < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sequence number cannot be negative"
            );
        }

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        List<BallResponse> balls = ballRepository
                .findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        matchId,
                        since
                )
                .stream()
                .map(BallResponse::from)
                .toList();

        return new BallsResponse(balls);
    }

    private MatchResponse toMatchResponse(
			Match match,
			List<Innings> innings
	) {

		List<InningsScoreResponse> inningsScores =
				innings.stream()
						.map(this::toInningsResponse)
						.toList();

		return new MatchResponse(
				match.getId(),
				match.getHomeTeam(),
				match.getAwayTeam(),
				match.getVenue(),
				match.getStatus(),
				match.getCurrentInnings(),
				match.getLastBallSeq(),
				inningsScores,
				match.getCreatedAt(),
				match.getStartedAt(),
				match.getCompletedAt()
		);
	}

    private InningsScoreResponse toInningsResponse(Innings innings) {

        ScoreSnapshot score = scoreCalculator.calculate(innings);

        return new InningsScoreResponse(
                innings.getId(),
                innings.getInningsNumber(),
                innings.getBattingTeam(),
                innings.getBowlingTeam(),
                innings.getStatus(),
                score.totalRuns(),
                score.wickets(),
                score.legalBalls(),
                score.overs(),
                score.runRate()
        );
    }
}