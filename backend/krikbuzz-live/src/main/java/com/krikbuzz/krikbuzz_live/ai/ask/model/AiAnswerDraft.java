package com.krikbuzz.krikbuzz_live.ai.ask.model;

import java.util.List;

public record AiAnswerDraft(
        String answer,
        List<NumericClaim> claims
) {
}