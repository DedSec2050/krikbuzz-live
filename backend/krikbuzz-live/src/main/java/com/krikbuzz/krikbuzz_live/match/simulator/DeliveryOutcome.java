package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

public record DeliveryOutcome(
        int runsOffBat,
        int extras,
        DeliveryType deliveryType,
        WicketType wicketType
) {
}