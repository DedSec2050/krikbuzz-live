package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.AiAnswerDraft;
import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;
import com.krikbuzz.krikbuzz_live.ai.ask.model.NumericClaim;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NumericalClaimValidatorTest {

    private NumericalClaimValidator validator;

    private MatchContext context;

    @BeforeEach
    void setUp() {

        validator = new NumericalClaimValidator();

        context = new MatchContext(
                null,
                "India",
                "Australia",
                "Mumbai",
                "LIVE",
                1,
                List.of(
                        new MatchContext.InningsContext(
                                1,
                                "India",
                                "Australia",
                                "IN_PROGRESS",
                                145,
                                4,
                                98,
                                "16.2",
                                8.88
                        )
                ),
                List.of()
        );
    }

    @Test
    void shouldAcceptCorrectNumericalClaims() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India are 145/4 after 16.2 overs.",
                List.of(
                        new NumericClaim(
                                "current_innings_runs",
                                "145"
                        ),
                        new NumericClaim(
                                "current_innings_wickets",
                                "4"
                        ),
                        new NumericClaim(
                                "current_innings_overs",
                                "16.2"
                        )
                )
        );

        assertTrue(validator.isValid(draft, context));
    }

    @Test
    void shouldRejectIncorrectRuns() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India are 150/4 after 16.2 overs.",
                List.of(
                        new NumericClaim(
                                "current_innings_runs",
                                "150"
                        ),
                        new NumericClaim(
                                "current_innings_wickets",
                                "4"
                        ),
                        new NumericClaim(
                                "current_innings_overs",
                                "16.2"
                        )
                )
        );

        assertFalse(validator.isValid(draft, context));
    }

    @Test
    void shouldRejectIncorrectWickets() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India are 145/5.",
                List.of(
                        new NumericClaim(
                                "current_innings_runs",
                                "145"
                        ),
                        new NumericClaim(
                                "current_innings_wickets",
                                "5"
                        )
                )
        );

        assertFalse(validator.isValid(draft, context));
    }

    @Test
    void shouldRejectUnsupportedNumericValue() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India are 145/4 and need 100 runs.",
                List.of(
                        new NumericClaim(
                                "current_innings_runs",
                                "145"
                        ),
                        new NumericClaim(
                                "current_innings_wickets",
                                "4"
                        )
                )
        );

        assertFalse(validator.isValid(draft, context));
    }

    @Test
    void shouldRejectUnsupportedFactKey() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India scored 145 runs.",
                List.of(
                        new NumericClaim(
                                "career_runs",
                                "145"
                        )
                )
        );

        assertFalse(validator.isValid(draft, context));
    }

    @Test
    void shouldAcceptAnswerWithoutNumericalClaims() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "The available match data does not contain that information.",
                List.of()
        );

        assertTrue(validator.isValid(draft, context));
    }

    @Test
    void shouldRejectNullDraft() {

        assertFalse(validator.isValid(null, context));
    }

    @Test
    void shouldRejectMissingClaims() {

        AiAnswerDraft draft = new AiAnswerDraft(
                "India scored 145 runs.",
                null
        );

        assertFalse(validator.isValid(draft, context));
    }
}