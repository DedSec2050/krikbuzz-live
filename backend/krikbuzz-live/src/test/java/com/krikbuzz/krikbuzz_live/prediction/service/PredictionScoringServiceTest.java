package com.krikbuzz.krikbuzz_live.prediction.service;

import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionBucket;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;
import com.krikbuzz.krikbuzz_live.prediction.repository.PredictionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;

class PredictionScoringServiceTest {

    private PredictionRepository predictionRepository;
    private BallRepository ballRepository;
    private PredictionScoringService scoringService;

    private UUID matchId;
    private UUID inningsId;

    @BeforeEach
    void setUp() {
        predictionRepository = mock(PredictionRepository.class);
        ballRepository = mock(BallRepository.class);

        scoringService = new PredictionScoringService(
                predictionRepository,
                ballRepository
        );

        matchId = UUID.randomUUID();
        inningsId = UUID.randomUUID();
    }

    @Test
    void shouldAwardTenPointsForExactBucket() {

        Prediction prediction = mock(Prediction.class);

        when(ballRepository.calculateRunsInOver(inningsId, 1))
                .thenReturn(8L);

        when(prediction.getBucket())
                .thenReturn(PredictionBucket.SIX_TO_TEN);

        when(predictionRepository
                .findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
                        matchId,
                        inningsId,
                        1,
                        PredictionStatus.PENDING
                ))
                .thenReturn(List.of(prediction));

        scoringService.scoreCompletedOver(matchId, inningsId, 1);

        verify(prediction).score(10);
        verify(predictionRepository).saveAll(List.of(prediction));
    }

    @Test
    void shouldAwardThreePointsForAdjacentBucket() {

        Prediction prediction = mock(Prediction.class);

        when(ballRepository.calculateRunsInOver(inningsId, 1))
                .thenReturn(8L);

        when(prediction.getBucket())
                .thenReturn(PredictionBucket.ZERO_TO_FIVE);

        when(predictionRepository
                .findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
                        matchId,
                        inningsId,
                        1,
                        PredictionStatus.PENDING
                ))
                .thenReturn(List.of(prediction));

        scoringService.scoreCompletedOver(matchId, inningsId, 1);

        verify(prediction).score(3);
    }

    @Test
    void shouldAwardZeroPointsForIncorrectBucket() {

        Prediction prediction = mock(Prediction.class);

        when(ballRepository.calculateRunsInOver(inningsId, 1))
                .thenReturn(15L);

        when(prediction.getBucket())
                .thenReturn(PredictionBucket.ZERO_TO_FIVE);

        when(predictionRepository
                .findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
                        matchId,
                        inningsId,
                        1,
                        PredictionStatus.PENDING
                ))
                .thenReturn(List.of(prediction));

        scoringService.scoreCompletedOver(matchId, inningsId, 1);

        verify(prediction).score(0);
    }

    @Test
    void shouldDoNothingWhenNoPendingPredictionsExist() {

        when(ballRepository.calculateRunsInOver(inningsId, 1))
                .thenReturn(5L);

        when(predictionRepository
                .findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
                        matchId,
                        inningsId,
                        1,
                        PredictionStatus.PENDING
                ))
                .thenReturn(List.of());

        scoringService.scoreCompletedOver(matchId, inningsId, 1);

        verify(predictionRepository, never()).saveAll(anyList());
    }
}