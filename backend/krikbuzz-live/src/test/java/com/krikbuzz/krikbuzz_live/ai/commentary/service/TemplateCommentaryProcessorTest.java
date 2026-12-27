package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateCommentaryProcessorTest {

    private final TemplateCommentaryProcessor processor =
            new TemplateCommentaryProcessor();

    @Test
    void usesRecordedBatterAndBowlerNamesForARecordedBoundary() {
        String commentary = processor.generate(ball(1, 4, 0, null, null));

        assertTrue(commentary.contains("Aarav Mehta"));
        assertTrue(commentary.contains("Dev Patel"));
        assertTrue(commentary.toLowerCase().contains("four"));
        assertFalse(processor.usesAi());
    }

    @Test
    void usesDismissedBatterNameForWicketsWithoutReplacingBowler() {
        String commentary = processor.generate(
                ball(2, 0, 0, WicketType.BOWLED, "Rohan Shah")
        );

        assertTrue(commentary.contains("Rohan Shah"));
        assertTrue(commentary.contains("Aarav Mehta"));
        assertTrue(commentary.contains("Dev Patel"));
    }

    @Test
    void formatsBatRunsSeparatelyFromExtras() {
        String commentary = processor.generate(ball(4, 1, 0, null, null));

        assertTrue(commentary.contains("1 run"));
        assertTrue(commentary.contains("Aarav Mehta"));
        assertTrue(commentary.contains("Dev Patel"));
    }

    @Test
    void distinguishesExtrasFromRunsOffTheBat() {
        String commentary = processor.generate(ball(3, 0, 1, null, null));

        assertTrue(commentary.contains("Dev Patel"));
        assertTrue(commentary.contains("Aarav Mehta"));
        assertTrue(commentary.contains("extra"));
        assertFalse(commentary.contains("dot ball"));
    }

    private BallResponse ball(
            long sequence,
            int runsOffBat,
            int extras,
            WicketType wicketType,
            String dismissedBatter
    ) {
        return new BallResponse(
                "ball",
                UUID.randomUUID(),
                UUID.randomUUID(),
                sequence,
                UUID.randomUUID(),
                1,
                "Aarav Mehta",
                "Ishaan Rao",
                "Dev Patel",
                runsOffBat,
                extras,
                runsOffBat + extras,
                DeliveryType.NORMAL,
                true,
                wicketType,
                dismissedBatter,
                Instant.now()
        );
    }
}
