package com.krikbuzz.krikbuzz_live.prediction.service;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.prediction.api.dto.PredictionRequest;
import com.krikbuzz.krikbuzz_live.prediction.api.dto.PredictionResponse;
import com.krikbuzz.krikbuzz_live.prediction.entity.Prediction;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionBucket;
import com.krikbuzz.krikbuzz_live.prediction.repository.PredictionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class PredictionService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final UserRepository userRepository;
    private final PredictionRepository predictionRepository;

    public PredictionService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            UserRepository userRepository,
            PredictionRepository predictionRepository
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.userRepository = userRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional
    public PredictionResponse submit(
            UUID matchId,
            String email,
            PredictionRequest request
    ) {

        // Use the same lock as MatchEngineService.
        // This serializes prediction submission against delivery recording.
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        User user = userRepository.findByEmail(
                        email.toLowerCase(Locale.ROOT)
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        if (match.getStatus().name().equals("COMPLETED")
                || match.getStatus().name().equals("ABANDONED")) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are closed for this match"
            );
        }

        Innings innings = inningsRepository
                .findByMatch_IdAndInningsNumber(
                        matchId,
                        request.innings()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Innings not found"
                ));

        if (innings.getStatus().name().equals("COMPLETED")) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are closed for this innings"
            );
        }

        // Only accept predictions for the next eligible over.
        int expectedOver = (innings.getLegalBalls() / 6) + 1;

        if (request.over() != expectedOver) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are only accepted for the next over"
            );
        }

        // Any delivery, including a wide or no-ball, locks the over.
        boolean overStarted = ballRepository
                .existsByInnings_IdAndOverNumber(
                        innings.getId(),
                        request.over()
                );

        if (overStarted) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Predictions are locked because this over has started"
            );
        }

        boolean alreadyPredicted = predictionRepository
                .existsByUser_IdAndMatch_IdAndInnings_IdAndOverNumber(
                        user.getId(),
                        matchId,
                        innings.getId(),
                        request.over()
                );

        if (alreadyPredicted) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already predicted for this over"
            );
        }

        PredictionBucket bucket;

        try {
            bucket = PredictionBucket.fromValue(request.bucket());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bucket must be one of: 0-5, 6-10, 11+"
            );
        }

        Prediction prediction = new Prediction(
                user,
                match,
                innings,
                request.over(),
                bucket
        );

        return PredictionResponse.from(
                predictionRepository.save(prediction)
        );
    }
}