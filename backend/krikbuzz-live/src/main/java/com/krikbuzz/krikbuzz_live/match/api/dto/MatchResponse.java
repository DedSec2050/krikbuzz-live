package com.krikbuzz.krikbuzz_live.match.api.dto;

import com.krikbuzz.krikbuzz_live.match.entity.MatchStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MatchResponse(
        UUID id,
        String homeTeam,
        String awayTeam,
        String venue,
        MatchStatus status,
        int currentInnings,
        long lastBallSeq,
        List<InningsScoreResponse> innings,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt
) {
}