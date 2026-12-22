
package com.krikbuzz.krikbuzz_live.prediction.api.dto;

import java.util.List;
import java.util.UUID;

public record LeaderboardResponse(
        UUID matchId,
        List<LeaderboardEntryResponse> leaderboard
) {
}
