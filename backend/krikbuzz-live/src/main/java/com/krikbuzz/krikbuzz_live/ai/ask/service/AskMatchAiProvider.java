package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.AiAnswerDraft;
import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;

public interface AskMatchAiProvider {

    AiAnswerDraft answer(
            String question,
            MatchContext context
    );
}