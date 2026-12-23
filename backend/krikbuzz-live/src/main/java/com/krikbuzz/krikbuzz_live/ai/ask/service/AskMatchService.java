package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.dto.AskMatchResponse;
import com.krikbuzz.krikbuzz_live.ai.ask.model.AiAnswerDraft;
import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;
import com.krikbuzz.krikbuzz_live.ai.common.AiCircuitBreaker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AskMatchService {

    private static final Logger log =
            LoggerFactory.getLogger(AskMatchService.class);

    private static final String AI_UNAVAILABLE =
            "Match assistant is temporarily unavailable. Please try again.";

    private static final String VALIDATION_FAILURE =
            "I couldn't verify that answer against the available match data.";

    private final MatchContextResolver contextResolver;
    private final AskMatchAiProvider aiProvider;
    private final NumericalClaimValidator claimValidator;
    private final AiCircuitBreaker circuitBreaker;

    public AskMatchService(
            MatchContextResolver contextResolver,
            AskMatchAiProvider aiProvider,
            NumericalClaimValidator claimValidator,
            AiCircuitBreaker circuitBreaker
    ) {
        this.contextResolver = contextResolver;
        this.aiProvider = aiProvider;
        this.claimValidator = claimValidator;
        this.circuitBreaker = circuitBreaker;
    }

    public AskMatchResponse ask(UUID matchId, String question) {

        MatchContext context = contextResolver.resolve(matchId);

        try {

            AiAnswerDraft draft = circuitBreaker.execute(
                    () -> aiProvider.answer(question.trim(), context)
            );

            if (!claimValidator.isValid(draft, context)) {

                log.warn(
                        "Numerical claim validation failed for match {}",
                        matchId
                );

                return new AskMatchResponse(VALIDATION_FAILURE);
            }

            return new AskMatchResponse(draft.answer().trim());

        } catch (RuntimeException exception) {

            log.error(
                    "Ask Match AI unavailable for match {}",
                    matchId,
                    exception
            );

            return new AskMatchResponse(AI_UNAVAILABLE);
        }
    }
}