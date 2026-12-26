package com.krikbuzz.krikbuzz_live.match.simulator;

import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class DeliveryGenerator {

    public DeliveryOutcome generate() {
        return generateForRoll(ThreadLocalRandom.current().nextInt(100));
    }

    DeliveryOutcome generateForRoll(int roll) {
        if (roll < 0 || roll >= 100) {
            throw new IllegalArgumentException("Roll must be between 0 and 99");
        }

        if (roll < 26) {
            return normal(0);
        }

        if (roll < 51) {
            return normal(1);
        }

        if (roll < 63) {
            return normal(2);
        }

        if (roll < 70) {
            return normal(3);
        }

        if (roll < 82) {
            return normal(4);
        }

        if (roll < 90) {
            return normal(6);
        }

        if (roll < 93) {
            return new DeliveryOutcome(
                    0,
                    1,
                    DeliveryType.WIDE,
                    null
            );
        }

        if (roll < 95) {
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