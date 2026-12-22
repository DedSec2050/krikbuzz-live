package com.krikbuzz.krikbuzz_live.prediction.api;

import com.krikbuzz.krikbuzz_live.prediction.api.dto.PredictionRequest;
import com.krikbuzz.krikbuzz_live.prediction.api.dto.PredictionResponse;
import com.krikbuzz.krikbuzz_live.prediction.service.PredictionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/matches/{matchId}/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public PredictionResponse submitPrediction(
            @PathVariable UUID matchId,
            @Valid @RequestBody PredictionRequest request,
            Authentication authentication
    ) {
        return predictionService.submit(
                matchId,
                authentication.getName(),
                request
        );
    }
}