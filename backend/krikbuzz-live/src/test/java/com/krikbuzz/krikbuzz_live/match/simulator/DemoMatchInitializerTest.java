package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoMatchInitializerTest {

    @Test
    void shouldStartWithIndiaBattingWhenNoPreviousFixtureExists() {
        MatchRepository matchRepository = Mockito.mock(MatchRepository.class);
        InningsRepository inningsRepository = Mockito.mock(InningsRepository.class);
        when(matchRepository.findAllByStatusOrderByCreatedAtDesc(MatchStatus.LIVE))
                .thenReturn(List.of());
        when(matchRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of());
        when(matchRepository.save(any(Match.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DemoMatchInitializer initializer =
                new DemoMatchInitializer(matchRepository, inningsRepository);

        Match match = initializer.initialize();

        assertEquals("India", match.getHomeTeam());
        assertEquals("Australia", match.getAwayTeam());
        assertEquals(MatchStatus.LIVE, match.getStatus());

        ArgumentCaptor<Innings> inningsCaptor = ArgumentCaptor.forClass(Innings.class);
        verify(inningsRepository).save(inningsCaptor.capture());
        assertEquals("India", inningsCaptor.getValue().getBattingTeam());
        assertEquals("Australia", inningsCaptor.getValue().getBowlingTeam());
    }

    @Test
    void shouldReverseThePreviousFixtureOrder() {
        MatchRepository matchRepository = Mockito.mock(MatchRepository.class);
        InningsRepository inningsRepository = Mockito.mock(InningsRepository.class);
        Match previousMatch = new Match(
                "India",
                "Australia",
                "Demo Cricket Stadium"
        );
        previousMatch.startInnings(1);
        previousMatch.complete();

        when(matchRepository.findAllByStatusOrderByCreatedAtDesc(MatchStatus.LIVE))
                .thenReturn(List.of());
        when(matchRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(previousMatch));
        when(matchRepository.save(any(Match.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DemoMatchInitializer initializer =
                new DemoMatchInitializer(matchRepository, inningsRepository);

        Match nextMatch = initializer.initialize();

        assertEquals("Australia", nextMatch.getHomeTeam());
        assertEquals("India", nextMatch.getAwayTeam());

        ArgumentCaptor<Innings> inningsCaptor = ArgumentCaptor.forClass(Innings.class);
        verify(inningsRepository).save(inningsCaptor.capture());
        assertEquals("Australia", inningsCaptor.getValue().getBattingTeam());
        assertEquals("India", inningsCaptor.getValue().getBowlingTeam());
    }

    @Test
    void shouldAlternateBackToIndiaWhenAustraliaWasLastHomeTeam() {
        MatchRepository matchRepository = Mockito.mock(MatchRepository.class);
        InningsRepository inningsRepository = Mockito.mock(InningsRepository.class);
        Match previousMatch = new Match(
                "Australia",
                "India",
                "Demo Cricket Stadium"
        );
        previousMatch.startInnings(1);
        previousMatch.complete();

        when(matchRepository.findAllByStatusOrderByCreatedAtDesc(MatchStatus.LIVE))
                .thenReturn(List.of());
        when(matchRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(previousMatch));
        when(matchRepository.save(any(Match.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DemoMatchInitializer initializer =
                new DemoMatchInitializer(matchRepository, inningsRepository);

        Match nextMatch = initializer.initialize();

        assertEquals("India", nextMatch.getHomeTeam());
        assertEquals("Australia", nextMatch.getAwayTeam());
    }

    @Test
    void shouldReuseAnActiveFixtureRegardlessOfItsHomeTeam() {
        MatchRepository matchRepository = Mockito.mock(MatchRepository.class);
        InningsRepository inningsRepository = Mockito.mock(InningsRepository.class);
        Match activeMatch = new Match(
                "Australia",
                "India",
                "Demo Cricket Stadium"
        );
        activeMatch.startInnings(1);

        when(matchRepository.findAllByStatusOrderByCreatedAtDesc(MatchStatus.LIVE))
                .thenReturn(List.of(activeMatch));

        DemoMatchInitializer initializer =
                new DemoMatchInitializer(matchRepository, inningsRepository);

        assertSame(activeMatch, initializer.initialize());
        verify(matchRepository, never()).save(any(Match.class));
        verify(inningsRepository, never()).save(any(Innings.class));
    }
}
