package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.ScoreCalculator;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class MatchContextResolver {

    private static final int RECENT_DELIVERY_LIMIT = 30;

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScoreCalculator scoreCalculator;

    public MatchContextResolver(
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
    public MatchContext resolve(UUID matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        List<Innings> inningsList =
                inningsRepository.findByMatch_IdOrderByInningsNumberAsc(
                        matchId
                );

        List<MatchContext.InningsContext> inningsContexts =
                inningsList.stream()
                        .map(this::toInningsContext)
                        .toList();

        List<Ball> allBalls = ballRepository
                .findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        matchId,
                        0
                );

        int startIndex = Math.max(
                0,
                allBalls.size() - RECENT_DELIVERY_LIMIT
        );

        List<MatchContext.DeliveryContext> recentDeliveries =
                allBalls.subList(startIndex, allBalls.size())
                        .stream()
                        .map(this::toDeliveryContext)
                        .toList();

        return new MatchContext(
                match.getId(),
                match.getHomeTeam(),
                match.getAwayTeam(),
                match.getVenue(),
                match.getStatus().name(),
                match.getCurrentInnings(),
                inningsContexts,
                recentDeliveries
        );
    }

    private MatchContext.InningsContext toInningsContext(
            Innings innings
    ) {

        ScoreSnapshot score = scoreCalculator.calculate(innings);

        return new MatchContext.InningsContext(
                innings.getInningsNumber(),
                innings.getBattingTeam(),
                innings.getBowlingTeam(),
                innings.getStatus().name(),
                score.totalRuns(),
                score.wickets(),
                score.legalBalls(),
                score.overs(),
                score.runRate()
        );
    }

    private MatchContext.DeliveryContext toDeliveryContext(Ball ball) {

        return new MatchContext.DeliveryContext(
                ball.getSequenceNumber(),
                ball.getOverNumber(),
                ball.getStriker(),
                ball.getNonStriker(),
                ball.getBowler(),
                ball.getRunsOffBat(),
                ball.getExtras(),
                ball.getTotalRuns(),
                ball.getDeliveryType().name(),
                ball.isLegalDelivery(),
                ball.getWicketType() == null
                        ? null
                        : ball.getWicketType().name()
        );
    }
}