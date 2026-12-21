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
        WicketType wicketType
) {
}