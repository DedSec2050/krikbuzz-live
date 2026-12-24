package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class MatchSimulator {

    private static final String HOME_TEAM = "India";
    private static final String AWAY_TEAM = "Australia";

    private static final String STRIKER = "Demo Batter A";
    private static final String NON_STRIKER = "Demo Batter B";
    private static final String BOWLER = "Demo Bowler";

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final MatchEngineService matchEngineService;
    private final DeliveryGenerator deliveryGenerator;
    private final DemoMatchInitializer demoMatchInitializer;
    private final int maxOvers;

    public MatchSimulator(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            MatchEngineService matchEngineService,
            DeliveryGenerator deliveryGenerator,
            DemoMatchInitializer demoMatchInitializer,
            @Value(
                    "${app.simulator.max-overs:20}"
            ) int maxOvers
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.matchEngineService = matchEngineService;
        this.deliveryGenerator = deliveryGenerator;
        this.demoMatchInitializer = demoMatchInitializer;
        this.maxOvers = maxOvers;
    }

    @Scheduled(
            fixedDelayString = "${app.simulator.interval-ms:3000}"
    )
    public void simulateDelivery() {
        demoMatchInitializer.initialize();

        Optional<Match> demoMatch = matchRepository
                .findAllByStatusOrderByCreatedAtDesc(MatchStatus.LIVE)
                .stream()
                .filter(match ->
                        HOME_TEAM.equals(match.getHomeTeam())
                        && AWAY_TEAM.equals(match.getAwayTeam())
                )
                .findFirst();

        if (demoMatch.isEmpty()) {
            return;
        }

        Match match = demoMatch.get();

        Optional<Innings> inningsResult = inningsRepository
                .findByMatch_IdAndInningsNumber(
                        match.getId(),
                        1
                );

        if (inningsResult.isEmpty()) {
            return;
        }

        Innings innings = inningsResult.get();

        if (innings.getWickets() >= 10
                || innings.getLegalBalls() >= maxOvers * 6) {
            matchEngineService.completeMatch(
                    match.getId(),
                    innings.getId()
            );
            return;
        }

        DeliveryOutcome outcome = deliveryGenerator.generate();

        RecordDeliveryCommand command = new RecordDeliveryCommand(
                match.getId(),
                innings.getId(),
                STRIKER,
                NON_STRIKER,
                BOWLER,
                outcome.runsOffBat(),
                outcome.extras(),
                outcome.deliveryType(),
                outcome.wicketType()
        );

        var recordedBall = matchEngineService.recordDelivery(command);

        ScoreSnapshot score = matchEngineService.getScore(
                innings.getId()
        );

        System.out.printf(
                "MATCH: %s vs %s | Ball: %d | Score: %d/%d | Overs: %s | RR: %.2f%n",
                HOME_TEAM,
                AWAY_TEAM,
                recordedBall.getSequenceNumber(),
                score.totalRuns(),
                score.wickets(),
                score.overs(),
                score.runRate()
        );

        if (score.wickets() >= 10
                || score.legalBalls() >= maxOvers * 6) {
            matchEngineService.completeMatch(
                    match.getId(),
                    innings.getId()
            );
        }
    }
}