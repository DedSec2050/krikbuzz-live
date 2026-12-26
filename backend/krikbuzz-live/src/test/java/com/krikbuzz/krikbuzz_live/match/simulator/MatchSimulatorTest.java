package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchSimulatorTest {

    @Test
    void replacesTheDismissedStrikerWithTheNextBatterFromTheLineup() {
        InningsRepository inningsRepository = mock(InningsRepository.class);
        MatchEngineService matchEngineService = mock(MatchEngineService.class);
        DeliveryGenerator deliveryGenerator = mock(DeliveryGenerator.class);
        DemoMatchInitializer demoMatchInitializer = mock(DemoMatchInitializer.class);

        UUID matchId = UUID.randomUUID();
        UUID inningsId = UUID.randomUUID();
        Match match = mock(Match.class);
        when(match.getId()).thenReturn(matchId);
        when(match.getHomeTeam()).thenReturn("India");
        when(match.getAwayTeam()).thenReturn("Australia");
        when(demoMatchInitializer.initialize()).thenReturn(match);

        Innings innings = mock(Innings.class);
        when(innings.getId()).thenReturn(inningsId);
        when(innings.getWickets()).thenReturn((short) 1);
        when(innings.getLegalBalls()).thenReturn(0);
        when(innings.getBattingTeam()).thenReturn("India");
        when(innings.getBowlingTeam()).thenReturn("Australia");
        when(inningsRepository.findByMatch_IdAndInningsNumber(matchId, 1))
                .thenReturn(Optional.of(innings));

        when(deliveryGenerator.generate()).thenReturn(
                new DeliveryOutcome(0, 0, DeliveryType.NORMAL, WicketType.CAUGHT)
        );

        Ball recordedBall = mock(Ball.class);
        when(recordedBall.getSequenceNumber()).thenReturn(2L);
        when(matchEngineService.recordDelivery(any(RecordDeliveryCommand.class)))
                .thenReturn(recordedBall);
        when(matchEngineService.getScore(inningsId))
                .thenReturn(new ScoreSnapshot(0, (short) 2, 1, "0.1", 0.0));

        MatchSimulator simulator = new MatchSimulator(
                inningsRepository,
                matchEngineService,
                deliveryGenerator,
                demoMatchInitializer,
                20
        );

        simulator.simulateDelivery();

        ArgumentCaptor<RecordDeliveryCommand> commandCaptor =
                ArgumentCaptor.forClass(RecordDeliveryCommand.class);
        verify(matchEngineService).recordDelivery(commandCaptor.capture());
        RecordDeliveryCommand command = commandCaptor.getValue();

        assertEquals("Kunal Arvind", command.striker());
        assertEquals("Rohan Vedant", command.nonStriker());
        assertEquals("Kunal Arvind", command.dismissedBatter());
    }
}
