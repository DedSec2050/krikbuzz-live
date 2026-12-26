package com.krikbuzz.krikbuzz_live.ai.ask.model;

import java.util.List;
import java.util.UUID;

public record MatchContext(
        UUID matchId,
        String homeTeam,
        String awayTeam,
        String venue,
        String matchStatus,
        int currentInnings,
        List<InningsContext> innings,
        List<DeliveryContext> recentDeliveries
) {

    public record InningsContext(
            int inningsNumber,
            String battingTeam,
            String bowlingTeam,
            String status,
            int totalRuns,
            int wickets,
            int legalBalls,
            String overs,
            double runRate
    ) {
    }

    public record DeliveryContext(
            long sequence,
            int over,
            String striker,
            String nonStriker,
            String bowler,
            int runsOffBat,
            int extras,
            int totalRuns,
            String deliveryType,
            boolean legalDelivery,
            String wicketType,
            String dismissedBatter
    ) {
    }
}