package com.krikbuzz.krikbuzz_live.prediction.repository;

import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PredictionRepository
        extends JpaRepository<Prediction, UUID> {

    boolean existsByUser_IdAndMatch_IdAndInnings_IdAndOverNumber(
            UUID userId,
            UUID matchId,
            UUID inningsId,
            int overNumber
    );

    List<Prediction> findByMatch_IdAndInnings_IdAndOverNumber(
            UUID matchId,
            UUID inningsId,
            int overNumber
    );

    List<Prediction> findByMatch_IdAndInnings_IdAndOverNumberAndStatus(
            UUID matchId,
            UUID inningsId,
            int overNumber,
            PredictionStatus status
    );
}