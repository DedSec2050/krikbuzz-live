
package com.krikbuzz.krikbuzz_live.prediction.api.dto;

import java.util.UUID;

public record LeaderboardEntryResponse(
        int rank,
        UUID userId,
        String name,
        long totalPoints,
        long predictionsScored
) {
}
