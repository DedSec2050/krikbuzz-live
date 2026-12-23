package com.krikbuzz.krikbuzz_live.ai.ask.api;

import com.krikbuzz.krikbuzz_live.ai.ask.dto.AskMatchRequest;
import com.krikbuzz.krikbuzz_live.ai.ask.dto.AskMatchResponse;
import com.krikbuzz.krikbuzz_live.ai.ask.service.AskMatchService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/matches/{matchId}/ask")
public class AskMatchController {

    private final AskMatchService askMatchService;

    public AskMatchController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('FAN', 'ADMIN')")
    public ResponseEntity<AskMatchResponse> ask(
            @PathVariable UUID matchId,
            @Valid @RequestBody AskMatchRequest request
    ) {

        return ResponseEntity.ok(
                askMatchService.ask(
                        matchId,
                        request.question()
                )
        );
    }
}