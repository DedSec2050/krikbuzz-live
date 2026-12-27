package com.krikbuzz.krikbuzz_live.ai.commentary.api;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryAvailability;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiCommentaryStatusControllerTest {

    @Test
    void reportsCommentaryAvailableWhenEnabledAndHealthy() {
        var controller = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                new AiCircuitBreaker(),
                true,
                true
        );

        assertTrue(controller.getStatus().available());
    }

    @Test
    void reportsCommentaryUnavailableWhenDisabledOrProviderFailed() {
        var availability = new AiCommentaryAvailability();
        var healthyController = new AiCommentaryStatusController(
                availability,
                new AiCircuitBreaker(),
                true,
                true
        );

        availability.markUnavailable();
        assertFalse(healthyController.getStatus().available());

        var disabledController = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                new AiCircuitBreaker(),
                true,
                false
        );
        assertFalse(disabledController.getStatus().available());
    }

    @Test
    void reportsCommentaryUnavailableWhenProviderCircuitIsOpen() {
        var circuitBreaker = new AiCircuitBreaker();
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                circuitBreaker.execute(() -> {
                    throw new IllegalStateException("Provider unavailable");
                });
            } catch (IllegalStateException ignored) {
            }
        }

        var controller = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                circuitBreaker,
                true,
                true
        );

        assertFalse(controller.getStatus().available());
    }
}
