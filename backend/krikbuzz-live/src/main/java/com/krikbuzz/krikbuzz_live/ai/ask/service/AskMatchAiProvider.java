package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;

public interface AskMatchAiProvider {

    String answer(String question, MatchContext context);
}