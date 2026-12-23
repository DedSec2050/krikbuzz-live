package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.dto.AskMatchResponse;
import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AskMatchService {

    private final MatchContextResolver contextResolver;
    private final AskMatchAiProvider aiProvider;

    public AskMatchService(
            MatchContextResolver contextResolver,
            AskMatchAiProvider aiProvider
    ) {
        this.contextResolver = contextResolver;
        this.aiProvider = aiProvider;
    }

    public AskMatchResponse ask(UUID matchId, String question) {

        MatchContext context = contextResolver.resolve(matchId);

        String answer = aiProvider.answer(
                question.trim(),
                context
        );

        return new AskMatchResponse(answer);
    }
}