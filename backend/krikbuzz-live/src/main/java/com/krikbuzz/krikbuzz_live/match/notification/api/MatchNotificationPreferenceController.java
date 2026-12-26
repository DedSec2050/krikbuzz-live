package com.krikbuzz.krikbuzz_live.match.notification.api;

import com.krikbuzz.krikbuzz_live.match.notification.api.dto.MatchNotificationPreferenceRequest;
import com.krikbuzz.krikbuzz_live.match.notification.api.dto.MatchNotificationPreferenceResponse;
import com.krikbuzz.krikbuzz_live.match.notification.service.MatchNotificationPreferenceService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/matches")
public class MatchNotificationPreferenceController {

    private final MatchNotificationPreferenceService preferenceService;

    public MatchNotificationPreferenceController(
            MatchNotificationPreferenceService preferenceService
    ) {
        this.preferenceService = preferenceService;
    }

    @PutMapping("/{matchId}/notifications")
    public MatchNotificationPreferenceResponse updatePreference(
            Authentication authentication,
            @PathVariable UUID matchId,
            @Valid @RequestBody MatchNotificationPreferenceRequest request
    ) {
        return preferenceService.update(
                authentication.getName(),
                matchId,
                request
        );
    }
}