
package com.krikbuzz.krikbuzz_live.prediction.api;

import com.krikbuzz.krikbuzz_live.prediction.api.dto.LeaderboardResponse;
import com.krikbuzz.krikbuzz_live.prediction.service.LeaderboardService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/matches/{matchId}/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(
            LeaderboardService leaderboardService
    ) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FAN', 'ADMIN')")
    public LeaderboardResponse getLeaderboard(
            @PathVariable UUID matchId
    ) {
        return leaderboardService.getLeaderboard(matchId);
    }
}
