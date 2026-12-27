package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import com.krikbuzz.krikbuzz_live.match.service.ScoreSnapshot;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchSimulatorTest {

    @Test
    void manuallySimulatesOneDeliveryForTheRequestedLiveDemoMatch() {
        MatchRepository matchRepository = mock(MatchRepository.class);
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
        when(match.getStatus()).thenReturn(MatchStatus.LIVE);
        when(matchRepository.findById(matchId)).thenReturn(Optional.of(match));

        Innings innings = mock(Innings.class);
        when(innings.getId()).thenReturn(inningsId);
        when(innings.getWickets()).thenReturn((short) 0);
        when(innings.getLegalBalls()).thenReturn(0);
        when(innings.getBattingTeam()).thenReturn("India");
        when(innings.getBowlingTeam()).thenReturn("Australia");
        when(inningsRepository.findByMatch_IdAndInningsNumber(matchId, 1))
                .thenReturn(Optional.of(innings));
        when(deliveryGenerator.generate())
                .thenReturn(new DeliveryOutcome(1, 0, DeliveryType.NORMAL, null));

        Ball recordedBall = mock(Ball.class);
        when(recordedBall.getId()).thenReturn(UUID.randomUUID());
        when(recordedBall.getMatch()).thenReturn(match);
        when(recordedBall.getInnings()).thenReturn(innings);
        when(recordedBall.getSequenceNumber()).thenReturn(1L);
        when(recordedBall.getDeliveryType()).thenReturn(DeliveryType.NORMAL);
        when(recordedBall.getCreatedAt()).thenReturn(Instant.EPOCH);
        when(matchEngineService.recordDelivery(any(RecordDeliveryCommand.class)))
                .thenReturn(recordedBall);
        when(matchEngineService.getScore(inningsId))
                .thenReturn(new ScoreSnapshot(1, (short) 0, 1, "0.1", 6.0));

        MatchSimulator simulator = new MatchSimulator(
                matchRepository,
                inningsRepository,
                matchEngineService,
                deliveryGenerator,
                demoMatchInitializer,
                20
        );

        var result = simulator.simulateDelivery(matchId);

        assertEquals(matchId, result.matchId());
        assertEquals(1, result.seq());
    }

    @Test
    void replacesTheDismissedStrikerWithTheNextBatterFromTheLineup() {
        MatchRepository matchRepository = mock(MatchRepository.class);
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
        when(recordedBall.getId()).thenReturn(UUID.randomUUID());
        when(recordedBall.getMatch()).thenReturn(match);
        when(recordedBall.getInnings()).thenReturn(innings);
        when(recordedBall.getSequenceNumber()).thenReturn(2L);
        when(recordedBall.getDeliveryType()).thenReturn(DeliveryType.NORMAL);
        when(recordedBall.getWicketType()).thenReturn(WicketType.CAUGHT);
        when(recordedBall.getCreatedAt()).thenReturn(Instant.EPOCH);
        when(matchEngineService.recordDelivery(any(RecordDeliveryCommand.class)))
                .thenReturn(recordedBall);
        when(matchEngineService.getScore(inningsId))
                .thenReturn(new ScoreSnapshot(0, (short) 2, 1, "0.1", 0.0));

        MatchSimulator simulator = new MatchSimulator(
                matchRepository,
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

    @Test
    void rejectsManualTriggerWhileScheduledSimulationIsRunning()
            throws InterruptedException {
        MatchRepository matchRepository = mock(MatchRepository.class);
        InningsRepository inningsRepository = mock(InningsRepository.class);
        MatchEngineService matchEngineService = mock(MatchEngineService.class);
        DeliveryGenerator deliveryGenerator = mock(DeliveryGenerator.class);
        DemoMatchInitializer demoMatchInitializer = mock(DemoMatchInitializer.class);

        Match match = mock(Match.class);
        UUID matchId = UUID.randomUUID();
        UUID inningsId = UUID.randomUUID();
        Innings innings = mock(Innings.class);
        when(match.getId()).thenReturn(matchId);
        when(innings.getId()).thenReturn(inningsId);
        when(innings.getWickets()).thenReturn((short) 0);
        when(innings.getLegalBalls()).thenReturn(0);
        when(innings.getBattingTeam()).thenReturn("India");
        when(innings.getBowlingTeam()).thenReturn("Australia");
        when(demoMatchInitializer.initialize()).thenReturn(match);
        when(inningsRepository.findByMatch_IdAndInningsNumber(matchId, 1))
                .thenReturn(Optional.of(innings));

        CountDownLatch generatorEntered = new CountDownLatch(1);
        CountDownLatch allowGeneratorToFinish = new CountDownLatch(1);
        when(deliveryGenerator.generate()).thenAnswer(invocation -> {
            generatorEntered.countDown();
            if (!allowGeneratorToFinish.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to finish test delivery");
            }
            return new DeliveryOutcome(0, 0, DeliveryType.NORMAL, null);
        });

        Ball recordedBall = mock(Ball.class);
        when(recordedBall.getMatch()).thenReturn(match);
        when(recordedBall.getInnings()).thenReturn(innings);
        when(matchEngineService.recordDelivery(any(RecordDeliveryCommand.class)))
                .thenReturn(recordedBall);
        when(matchEngineService.getScore(inningsId))
                .thenReturn(new ScoreSnapshot(0, (short) 0, 1, "0.1", 0.0));

        MatchSimulator simulator = new MatchSimulator(
                matchRepository,
                inningsRepository,
                matchEngineService,
                deliveryGenerator,
                demoMatchInitializer,
                20
        );
        Thread scheduledTick = new Thread(simulator::simulateDelivery);
        scheduledTick.start();

        try {
            if (!generatorEntered.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Scheduled tick did not enter delivery generation");
            }

            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> simulator.simulateDelivery(UUID.randomUUID())
            );

            assertEquals(409, exception.getStatusCode().value());
        } finally {
            allowGeneratorToFinish.countDown();
            scheduledTick.join(5000);
        }

        assertFalse(scheduledTick.isAlive());
    }
}
