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

    private static final String INDIA = "India";
    private static final String AUSTRALIA = "Australia";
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
    public Match initialize() {

        List<Match> liveDemoMatches = matchRepository
                .findAllByStatusOrderByCreatedAtDesc(
                        MatchStatus.LIVE
                )
                .stream()
                .filter(this::isIndiaAustraliaMatch)
                .toList();

        if (!liveDemoMatches.isEmpty()) {
            liveDemoMatches.stream()
                    .skip(1)
                    .forEach(Match::abandon);
            return liveDemoMatches.getFirst();
        }

        String homeTeam = matchRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(this::isIndiaAustraliaMatch)
                .findFirst()
                .map(this::nextHomeTeam)
                .orElse(INDIA);
        String awayTeam = INDIA.equals(homeTeam) ? AUSTRALIA : INDIA;

        Match match = new Match(
                homeTeam,
                awayTeam,
                VENUE
        );

        match.startInnings(1);
        Match savedMatch = matchRepository.save(match);

        Innings firstInnings = new Innings(
                savedMatch,
                1,
                homeTeam,
                awayTeam
        );

        inningsRepository.save(firstInnings);
        return savedMatch;
    }

    private boolean isIndiaAustraliaMatch(Match match) {
        return (INDIA.equals(match.getHomeTeam())
                && AUSTRALIA.equals(match.getAwayTeam()))
                || (AUSTRALIA.equals(match.getHomeTeam())
                && INDIA.equals(match.getAwayTeam()));
    }

    private String nextHomeTeam(Match previousMatch) {
        return INDIA.equals(previousMatch.getHomeTeam())
                ? AUSTRALIA
                : INDIA;
    }
}