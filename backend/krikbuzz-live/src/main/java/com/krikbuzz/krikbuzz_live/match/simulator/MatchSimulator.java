package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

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

    private final InningsRepository inningsRepository;
    private final MatchEngineService matchEngineService;
    private final DeliveryGenerator deliveryGenerator;
    private final DemoMatchInitializer demoMatchInitializer;
    private final int maxOvers;

    public MatchSimulator(
            InningsRepository inningsRepository,
            MatchEngineService matchEngineService,
            DeliveryGenerator deliveryGenerator,
            DemoMatchInitializer demoMatchInitializer,
            @Value(
                    "${app.simulator.max-overs:20}"
            ) int maxOvers
    ) {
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
        Match match = demoMatchInitializer.initialize();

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