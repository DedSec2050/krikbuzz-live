package com.krikbuzz.krikbuzz_live.websocket.event;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

public record BallRecordedEvent(
        BallResponse ball
) {
}