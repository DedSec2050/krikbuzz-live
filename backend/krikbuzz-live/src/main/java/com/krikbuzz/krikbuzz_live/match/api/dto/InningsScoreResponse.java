package com.krikbuzz.krikbuzz_live.match.api.dto;

import com.krikbuzz.krikbuzz_live.match.entity.InningsStatus;

import java.util.UUID;

public record InningsScoreResponse(
        UUID id,
        int inningsNumber,
        String battingTeam,
        String bowlingTeam,
        InningsStatus status,
        int totalRuns,
        short wickets,
        int legalBalls,
        String overs,
        double runRate
) {
}