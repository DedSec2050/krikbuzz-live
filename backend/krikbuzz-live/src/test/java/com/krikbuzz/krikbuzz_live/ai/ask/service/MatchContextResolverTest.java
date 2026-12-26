package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.ScoreCalculator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchContextResolverTest {

    @Test
    void includesTheRecordedDismissedBatterInRecentDeliveryContext() {
        MatchRepository matchRepository = mock(MatchRepository.class);
        InningsRepository inningsRepository = mock(InningsRepository.class);
        BallRepository ballRepository = mock(BallRepository.class);
        UUID matchId = UUID.randomUUID();

        Match match = new Match("India", "Australia", "Demo Stadium");
        Innings innings = new Innings(match, 1, "India", "Australia");
        Ball wicket = new Ball(
                match,
                innings,
                1,
                1,
                "Aarav Nanduri",
                "Rohan Vedant",
                "Mason Callaghan",
                0,
                0,
                DeliveryType.NORMAL,
                WicketType.RUN_OUT,
                "Rohan Vedant"
        );

        when(matchRepository.findById(matchId)).thenReturn(Optional.of(match));
        when(inningsRepository.findByMatch_IdOrderByInningsNumberAsc(matchId))
                .thenReturn(List.of(innings));
        when(ballRepository.findTop30ByMatch_IdOrderBySequenceNumberDesc(matchId))
                .thenReturn(List.of(wicket));

        MatchContextResolver resolver = new MatchContextResolver(
                matchRepository,
                inningsRepository,
                ballRepository,
                new ScoreCalculator()
        );

        MatchContext context = resolver.resolve(matchId);

        assertEquals(
                "Rohan Vedant",
                context.recentDeliveries().getFirst().dismissedBatter()
        );
    }
}
