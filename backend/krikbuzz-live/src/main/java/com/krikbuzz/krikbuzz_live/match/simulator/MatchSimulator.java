package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class MatchSimulator {

    private static final String INDIA = "India";
    private static final String AUSTRALIA = "Australia";

    private static final List<String> INDIA_BATTERS = List.of(
            "Aarav Nanduri",
            "Rohan Vedant",
            "Kunal Arvind",
            "Mihir Deshpande",
            "Nikhil Sarin",
            "Tanish Mehta",
            "Vivek Nayar",
            "Arjun Devkar",
            "Samar Iyer",
            "Kabir Varma",
            "Dhruv Soman"
    );
    private static final List<String> AUSTRALIA_BATTERS = List.of(
            "Callum Wetherby",
            "Bennett Carrow",
            "Hugh Davenant",
            "Lachlan Ainsworth",
            "Nolan Easton",
            "Riley Hartwell",
            "Elliot Marlow",
            "Cameron Bellamy",
            "Toby Fairchild",
            "Jasper Whitlock",
            "Flynn Redford"
    );
    private static final List<String> INDIA_BOWLERS = List.of(
            "Dev Malhotra",
            "Ishaan Rathore",
            "Pranav Bedi",
            "Yash Tiwari",
            "Aditya Kelkar"
    );
    private static final List<String> AUSTRALIA_BOWLERS = List.of(
            "Mason Callaghan",
            "Cooper Hayes",
            "Liam Ashford",
            "Noah Kensington",
            "Ethan Corbett"
    );

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final MatchEngineService matchEngineService;
    private final DeliveryGenerator deliveryGenerator;
    private final DemoMatchInitializer demoMatchInitializer;
    private final int maxOvers;
    private final AtomicBoolean simulationInProgress = new AtomicBoolean();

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
        if (!simulationInProgress.compareAndSet(false, true)) {
            return;
        }

        try {
            Match match = demoMatchInitializer.initialize();
            recordNextDelivery(match);
        } finally {
            simulationInProgress.set(false);
        }
    }

    public BallResponse simulateDelivery(UUID matchId) {
        if (!simulationInProgress.compareAndSet(false, true)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A match simulation is already in progress"
            );
        }

        try {
            Match match = matchRepository.findById(matchId)
                    .filter(this::isLiveDemoMatch)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Live demo match not found"
                    ));

            return recordNextDelivery(match)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "The match is already complete"
                    ));
        } finally {
            simulationInProgress.set(false);
        }
    }

    private Optional<BallResponse> recordNextDelivery(Match match) {
        Optional<Innings> inningsResult =
                inningsRepository.findByMatch_IdAndInningsNumber(
                        match.getId(),
                        1
                );

        if (inningsResult.isEmpty()) {
            return Optional.empty();
        }

        Innings innings = inningsResult.get();

        if (innings.getWickets() >= 10
                || innings.getLegalBalls() >= maxOvers * 6) {
            matchEngineService.completeMatch(
                    match.getId(),
                    innings.getId()
            );
            return Optional.empty();
        }

        DeliveryOutcome outcome = deliveryGenerator.generate();
        List<String> battingLineup = battingLineup(innings.getBattingTeam());
        List<String> bowlingLineup = bowlingLineup(innings.getBowlingTeam());
        int wickets = innings.getWickets();
        int strikerIndex = wickets == 0
                ? 0
                : Math.min(wickets + 1, battingLineup.size() - 1);
        int nonStrikerIndex = 1;
        int bowlerIndex = (innings.getLegalBalls() / 6) % bowlingLineup.size();
        String striker = battingLineup.get(strikerIndex);
        String nonStriker = battingLineup.get(nonStrikerIndex);
        String dismissedBatter = outcome.wicketType() == null
                ? null
                : striker;

        RecordDeliveryCommand command = new RecordDeliveryCommand(
                match.getId(),
                innings.getId(),
                striker,
                nonStriker,
                bowlingLineup.get(bowlerIndex),
                outcome.runsOffBat(),
                outcome.extras(),
                outcome.deliveryType(),
                outcome.wicketType(),
                dismissedBatter
        );

        var recordedBall = matchEngineService.recordDelivery(command);

        ScoreSnapshot score = matchEngineService.getScore(
                innings.getId()
        );

        System.out.printf(
                "MATCH: %s vs %s | Ball: %d | Score: %d/%d | Overs: %s | RR: %.2f%n",
                match.getHomeTeam(),
                match.getAwayTeam(),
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

        return Optional.of(BallResponse.from(recordedBall));
    }

    private boolean isLiveDemoMatch(Match match) {
        return match.getStatus() == MatchStatus.LIVE
                && ((INDIA.equals(match.getHomeTeam())
                && AUSTRALIA.equals(match.getAwayTeam()))
                || (AUSTRALIA.equals(match.getHomeTeam())
                && INDIA.equals(match.getAwayTeam())));
    }

    private List<String> battingLineup(String team) {
        if (INDIA.equals(team)) {
            return INDIA_BATTERS;
        }
        if (AUSTRALIA.equals(team)) {
            return AUSTRALIA_BATTERS;
        }
        throw new IllegalArgumentException(
                "No simulated batting lineup configured for team: " + team
        );
    }

    private List<String> bowlingLineup(String team) {
        if (INDIA.equals(team)) {
            return INDIA_BOWLERS;
        }
        if (AUSTRALIA.equals(team)) {
            return AUSTRALIA_BOWLERS;
        }
        throw new IllegalArgumentException(
                "No simulated bowling lineup configured for team: " + team
        );
    }
}