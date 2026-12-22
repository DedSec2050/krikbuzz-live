
package com.krikbuzz.krikbuzz_live.prediction.service;

import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.prediction.api.dto.LeaderboardEntryResponse;
import com.krikbuzz.krikbuzz_live.prediction.api.dto.LeaderboardResponse;
import com.krikbuzz.krikbuzz_live.prediction.entity.PredictionStatus;
import com.krikbuzz.krikbuzz_live.prediction.repository.LeaderboardProjection;
import com.krikbuzz.krikbuzz_live.prediction.repository.PredictionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class LeaderboardService {

    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;

    public LeaderboardService(
            MatchRepository matchRepository,
            PredictionRepository predictionRepository
    ) {
        this.matchRepository = matchRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(UUID matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        List<LeaderboardProjection> results =
                predictionRepository.findLeaderboard(
                        matchId,
                        PredictionStatus.SCORED
                );

        List<LeaderboardEntryResponse> leaderboard =
                new ArrayList<>();

        long previousPoints = Long.MIN_VALUE;
        int currentRank = 0;

        for (int i = 0; i < results.size(); i++) {

            LeaderboardProjection result = results.get(i);

            long points = result.getTotalPoints() == null
                    ? 0L
                    : result.getTotalPoints();

            if (points != previousPoints) {
                currentRank = i + 1;
                previousPoints = points;
            }

            leaderboard.add(
                    new LeaderboardEntryResponse(
                            currentRank,
                            result.getUserId(),
                            result.getUserName(),
                            points,
                            result.getPredictionsScored()
                    )
            );
        }

        return new LeaderboardResponse(matchId, leaderboard);
    }
}
