package com.krikbuzz.krikbuzz_live.match.api.dto;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

import java.time.Instant;
import java.util.UUID;

public record BallResponse(
        String type,
        UUID id,
        long seq,
        UUID inningsId,
        int over,
        String striker,
        String nonStriker,
        String bowler,
        int runsOffBat,
        int extras,
        int totalRuns,
        DeliveryType deliveryType,
        boolean legalDelivery,
        WicketType wicketType,
        Instant createdAt
) {

    public static BallResponse from(Ball ball) {
        return new BallResponse(
                "ball",
                ball.getId(),
                ball.getSequenceNumber(),
                ball.getInnings().getId(),
                ball.getOverNumber(),
                ball.getStriker(),
                ball.getNonStriker(),
                ball.getBowler(),
                ball.getRunsOffBat(),
                ball.getExtras(),
                ball.getTotalRuns(),
                ball.getDeliveryType(),
                ball.isLegalDelivery(),
                ball.getWicketType(),
                ball.getCreatedAt()
        );
    }
}