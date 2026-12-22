package com.krikbuzz.krikbuzz_live.prediction.service;

import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionBucket;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;
import com.krikbuzz.krikbuzz_live.prediction.repository.PredictionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PredictionScoringService {

    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;

    public PredictionScoringService(
            PredictionRepository predictionRepository,
            BallRepository ballRepository
    ) {
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional
    public void scoreCompletedOver(
            UUID matchId,
            UUID inningsId,
            int overNumber
    ) {

        Long actualRuns = ballRepository.calculateRunsInOver(
                inningsId,
                overNumber
        );

        PredictionBucket actualBucket = determineBucket(actualRuns);

        List<Prediction> predictions = predictionRepository
                .findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
                        matchId,
                        inningsId,
                        overNumber,
                        PredictionStatus.PENDING
                );

        if (predictions.isEmpty()) {
            return;
        }

        for (Prediction prediction : predictions) {

            int points = calculatePoints(
                    prediction.getBucket(),
                    actualBucket
            );

            prediction.score(points);
        }

        predictionRepository.saveAll(predictions);
    }

    private PredictionBucket determineBucket(long runs) {

        if (runs <= 5) {
            return PredictionBucket.ZERO_TO_FIVE;
        }

        if (runs <= 10) {
            return PredictionBucket.SIX_TO_TEN;
        }

        return PredictionBucket.ELEVEN_PLUS;
    }

    private int calculatePoints(
            PredictionBucket predicted,
            PredictionBucket actual
    ) {

        if (predicted == actual) {
            return 10;
        }

        int distance = Math.abs(
                predicted.ordinal() - actual.ordinal()
        );

        return distance == 1 ? 3 : 0;
    }
}