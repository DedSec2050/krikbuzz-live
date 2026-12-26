package com.krikbuzz.krikbuzz_live.match.simulator;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeliveryGeneratorTest {

    @Test
    void generatesWicketsForFivePercentOfRollValues() {
        DeliveryGenerator generator = new DeliveryGenerator();

        long wicketCount = IntStream.range(0, 100)
                .mapToObj(generator::generateForRoll)
                .filter(outcome -> outcome.wicketType() != null)
                .count();

        assertEquals(5, wicketCount);
    }
}
