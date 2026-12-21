package com.krikbuzz.krikbuzz_live.match.api;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallsResponse;
import com.krikbuzz.krikbuzz_live.match.api.dto.MatchResponse;
import com.krikbuzz.krikbuzz_live.match.service.MatchQueryService;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchQueryService matchQueryService;

    public MatchController(MatchQueryService matchQueryService) {
        this.matchQueryService = matchQueryService;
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
}