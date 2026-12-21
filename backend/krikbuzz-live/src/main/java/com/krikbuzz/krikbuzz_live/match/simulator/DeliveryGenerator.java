package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class DeliveryGenerator {

    public DeliveryOutcome generate() {

        int roll = ThreadLocalRandom.current().nextInt(100);

        if (roll < 30) {
            return normal(0);
        }

        if (roll < 55) {
            return normal(1);
        }

        if (roll < 67) {
            return normal(2);
        }

        if (roll < 74) {
            return normal(3);
        }

        if (roll < 86) {
            return normal(4);
        }

        if (roll < 94) {
            return normal(6);
        }

        if (roll < 97) {
            return new DeliveryOutcome(
                    0,
                    1,
                    DeliveryType.WIDE,
                    null
            );
        }

        if (roll < 99) {
            return new DeliveryOutcome(
                    0,
                    1,
                    DeliveryType.NO_BALL,
                    null
            );
        }

        return new DeliveryOutcome(
                0,
                0,
                DeliveryType.NORMAL,
                randomWicket()
        );
    }

    private DeliveryOutcome normal(int runs) {
        return new DeliveryOutcome(
                runs,
                0,
                DeliveryType.NORMAL,
                null
        );
    }

    private WicketType randomWicket() {
        WicketType[] types = {
                WicketType.BOWLED,
                WicketType.CAUGHT,
                WicketType.LBW,
                WicketType.RUN_OUT
        };

        return types[
                ThreadLocalRandom.current().nextInt(types.length)
        ];
    }
}