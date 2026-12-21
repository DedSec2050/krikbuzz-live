package com.krikbuzz.krikbuzz_live.match.service;

import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import org.springframework.stereotype.Component;

@Component
public class ScoreCalculator {

    public ScoreSnapshot calculate(Innings innings) {
        int totalRuns = innings.getTotalRuns();
        short wickets = innings.getWickets();
        int legalBalls = innings.getLegalBalls();

        double runRate = legalBalls == 0
                ? 0.0
                : (totalRuns * 6.0) / legalBalls;

        return new ScoreSnapshot(
                totalRuns,
                wickets,
                legalBalls,
                formatOvers(legalBalls),
                runRate
        );
    }

    public String formatOvers(int legalBalls) {
        if (legalBalls < 0) {
            throw new IllegalArgumentException(
                    "Legal balls cannot be negative"
            );
        }

        return (legalBalls / 6) + "." + (legalBalls % 6);
    }
}