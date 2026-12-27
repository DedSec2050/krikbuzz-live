package com.krikbuzz.krikbuzz_live.ai.commentary.api;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryStatusResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryAvailability;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai/commentary")
public class AiCommentaryStatusController {

    private final AiCommentaryAvailability availability;
    private final AiCircuitBreaker circuitBreaker;
    private final boolean commentaryEnabled;
    private final boolean providerEnabled;
    private final String mode;

    public AiCommentaryStatusController(
            AiCommentaryAvailability availability,
            AiCircuitBreaker circuitBreaker,
            @Value("${app.ai.commentary.enabled:true}")
            boolean commentaryEnabled,
            @Value("${app.ai.commentary.azure.enabled:false}")
            boolean providerEnabled,
            @Value("${app.ai.commentary.mode:ai}")
            String mode
    ) {
        this.availability = availability;
        this.circuitBreaker = circuitBreaker;
        this.commentaryEnabled = commentaryEnabled;
        this.providerEnabled = providerEnabled;
        this.mode = mode;
    }

    @GetMapping("/status")
    public AiCommentaryStatusResponse getStatus() {
        boolean available = commentaryEnabled && (
                "template".equalsIgnoreCase(mode)
                        || (providerEnabled
                        && availability.isAvailable()
                        && !"OPEN".equals(circuitBreaker.getState()))
        );
        return new AiCommentaryStatusResponse(available, mode);
    }
}
