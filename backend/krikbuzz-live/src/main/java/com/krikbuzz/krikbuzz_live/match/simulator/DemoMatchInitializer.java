package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DemoMatchInitializer {

    private static final String HOME_TEAM = "India";
    private static final String AWAY_TEAM = "Australia";
    private static final String VENUE = "Demo Cricket Stadium";

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;

    public DemoMatchInitializer(
            MatchRepository matchRepository,
            InningsRepository inningsRepository
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
    }

    @Transactional
    public void initialize() {

        List<Match> liveDemoMatches = matchRepository
                .findAllByStatusOrderByCreatedAtDesc(
                        MatchStatus.LIVE
                )
                .stream()
                .filter(match ->
                        HOME_TEAM.equals(match.getHomeTeam())
                        && AWAY_TEAM.equals(match.getAwayTeam())
                )
                .toList();

        if (!liveDemoMatches.isEmpty()) {
            liveDemoMatches.stream()
                    .skip(1)
                    .forEach(Match::abandon);
            return;
        }

        Match match = new Match(
                HOME_TEAM,
                AWAY_TEAM,
                VENUE
        );

        match.startInnings(1);
        matchRepository.save(match);

        Innings firstInnings = new Innings(
                match,
                1,
                HOME_TEAM,
                AWAY_TEAM
        );

        inningsRepository.save(firstInnings);
    }
}