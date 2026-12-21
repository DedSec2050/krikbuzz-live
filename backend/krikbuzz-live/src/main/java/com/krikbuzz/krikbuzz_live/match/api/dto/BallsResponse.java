package com.krikbuzz.krikbuzz_live.match.api.dto;

import java.util.List;

public record BallsResponse(
        List<BallResponse> balls
) {
}