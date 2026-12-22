package com.krikbuzz.krikbuzz_live.prediction.api.dto;

import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;

import java.time.Instant;
import java.util.UUID;

public record PredictionResponse(
        UUID id,
        UUID matchId,
        UUID inningsId,
        int innings,
        int over,
        String bucket,
        PredictionStatus status,
        int points,
        Instant createdAt
) {

    public static PredictionResponse from(Prediction prediction) {
        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getId(),
                prediction.getInnings().getId(),
                prediction.getInnings().getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getBucket().getValue(),
                prediction.getStatus(),
                prediction.getPoints(),
                prediction.getCreatedAt()
        );
    }
}