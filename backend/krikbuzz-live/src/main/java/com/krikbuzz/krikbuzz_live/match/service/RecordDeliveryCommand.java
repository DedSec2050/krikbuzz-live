package com.krikbuzz.krikbuzz_live.match.service;

import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

import java.util.UUID;

public record RecordDeliveryCommand(
        UUID matchId,
        UUID inningsId,
        String striker,
        String nonStriker,
        String bowler,
        int runsOffBat,
        int extras,
        DeliveryType deliveryType,
        WicketType wicketType,
        String dismissedBatter
) {

    public RecordDeliveryCommand(
            UUID matchId,
            UUID inningsId,
            String striker,
            String nonStriker,
            String bowler,
            int runsOffBat,
            int extras,
            DeliveryType deliveryType,
            WicketType wicketType
    ) {
        this(
                matchId,
                inningsId,
                striker,
                nonStriker,
                bowler,
                runsOffBat,
                extras,
                deliveryType,
                wicketType,
                wicketType == null ? null : striker
        );
    }

    public RecordDeliveryCommand {
        if (wicketType == null && dismissedBatter != null) {
            throw new IllegalArgumentException(
                    "A dismissed batter requires a wicket"
            );
        }

        if (wicketType != null
                && (dismissedBatter == null
                || (!dismissedBatter.equals(striker)
                && !dismissedBatter.equals(nonStriker)))) {
            throw new IllegalArgumentException(
                    "Dismissed batter must be the striker or non-striker"
            );
        }
    }
}