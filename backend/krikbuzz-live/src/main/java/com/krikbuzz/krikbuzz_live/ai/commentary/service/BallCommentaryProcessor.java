package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

public interface BallCommentaryProcessor {

    String generate(BallResponse ball);

    String provider();

    String deployment();

    default boolean usesAi() {
        return true;
    }
}