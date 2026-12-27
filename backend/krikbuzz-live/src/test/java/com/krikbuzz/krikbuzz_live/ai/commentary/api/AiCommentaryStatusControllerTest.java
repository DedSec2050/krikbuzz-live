package com.krikbuzz.krikbuzz_live.ai.commentary.api;

import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryAvailability;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiCommentaryStatusControllerTest {

    @Test
    void reportsCommentaryAvailableWhenEnabledAndHealthy() {
        var controller = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                new AiCircuitBreaker(),
                true,
                true,
                "ai"
        );

        assertTrue(controller.getStatus().available());
        assertEquals("ai", controller.getStatus().mode());
    }

    @Test
    void reportsCommentaryUnavailableWhenDisabledOrProviderFailed() {
        var availability = new AiCommentaryAvailability();
        var healthyController = new AiCommentaryStatusController(
                availability,
                new AiCircuitBreaker(),
                true,
                true,
                "ai"
        );

        availability.markUnavailable();
        assertFalse(healthyController.getStatus().available());

        var disabledController = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                new AiCircuitBreaker(),
                true,
                false,
                "ai"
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
                true,
                "ai"
        );

        assertFalse(controller.getStatus().available());
    }

    @Test
    void reportsTemplateModeAvailableWithoutAnAiProvider() {
        var controller = new AiCommentaryStatusController(
                new AiCommentaryAvailability(),
                new AiCircuitBreaker(),
                true,
                false,
                "template"
        );

        assertTrue(controller.getStatus().available());
        assertEquals("template", controller.getStatus().mode());
    }
}
