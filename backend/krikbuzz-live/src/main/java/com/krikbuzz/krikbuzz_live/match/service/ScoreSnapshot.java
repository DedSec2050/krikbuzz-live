package com.krikbuzz.krikbuzz_live.match.service;

public record ScoreSnapshot(
        int totalRuns,
        short wickets,
        int legalBalls,
        String overs,
        double runRate
) {
}