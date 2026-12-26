package com.krikbuzz.krikbuzz_live.match.notification.api.dto;

import java.util.UUID;

public record MatchNotificationPreferenceResponse(
        UUID matchId,
        boolean wicketsEnabled
) {}