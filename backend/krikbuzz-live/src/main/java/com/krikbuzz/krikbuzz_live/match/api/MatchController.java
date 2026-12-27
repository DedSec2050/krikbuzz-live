package com.krikbuzz.krikbuzz_live.match.api;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryPageResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryReplayService;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallsResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.MatchResponse;
import com.krikbuzz.krikbuzz_live.match.service.MatchQueryService;
import com.krikbuzz.krikbuzz_live.match.simulator.MatchSimulator;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchQueryService matchQueryService;
    private final AiCommentaryReplayService commentaryReplayService;
    private final MatchSimulator matchSimulator;

    public MatchController(
            MatchQueryService matchQueryService,
            AiCommentaryReplayService commentaryReplayService,
            MatchSimulator matchSimulator
    ) {
        this.matchQueryService = matchQueryService;
        this.commentaryReplayService = commentaryReplayService;
        this.matchSimulator = matchSimulator;
    }

    @GetMapping
    public List<MatchResponse> getMatches() {
        return matchQueryService.getMatches();
    }

    @GetMapping("/{id}/balls")
    public BallsResponse getBalls(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") long since
    ) {
        return matchQueryService.getBalls(id, since);
    }

    @GetMapping("/{id}/commentary")
    public AiCommentaryPageResponse getCommentary(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") long since,
            @RequestParam(defaultValue = "50") int limit
    ) {
        return commentaryReplayService.getPageAfter(
                id,
                since,
                limit
        );
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public BallResponse simulateNextDelivery(@PathVariable UUID id) {
        return matchSimulator.simulateDelivery(id);
    }
}