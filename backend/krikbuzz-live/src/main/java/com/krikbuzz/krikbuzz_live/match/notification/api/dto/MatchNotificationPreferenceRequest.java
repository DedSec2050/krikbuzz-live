package com.krikbuzz.krikbuzz_live.match.notification.api.dto;

import jakarta.validation.constraints.NotNull;

public record MatchNotificationPreferenceRequest(
        @NotNull
        Boolean wicketsEnabled
) {}