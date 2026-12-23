package com.krikbuzz.krikbuzz_live.ai.ask.service;

import com.krikbuzz.krikbuzz_live.ai.ask.model.AiAnswerDraft;
import com.krikbuzz.krikbuzz_live.ai.ask.model.MatchContext;
import com.krikbuzz.krikbuzz_live.ai.ask.model.NumericClaim;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class NumericalClaimValidator {

    private static final Pattern NUMBER_PATTERN =
            Pattern.compile("(?<![A-Za-z])\\d+(?:\\.\\d+)?");

    public boolean isValid(
            AiAnswerDraft draft,
            MatchContext context
    ) {

        if (draft == null
                || draft.answer() == null
                || draft.answer().isBlank()
                || draft.claims() == null) {
            return false;
        }

        Map<String, String> authoritativeFacts =
                buildFacts(context);

        Set<String> verifiedValues = new HashSet<>();

        for (NumericClaim claim : draft.claims()) {

            if (claim == null
                    || claim.factKey() == null
                    || claim.value() == null
                    || claim.value().isBlank()) {
                return false;
            }

            String expectedValue =
                    authoritativeFacts.get(claim.factKey());

            if (expectedValue == null
                    || !expectedValue.equals(claim.value())) {
                return false;
            }

            verifiedValues.add(claim.value());
        }

        Matcher matcher =
                NUMBER_PATTERN.matcher(draft.answer());

        while (matcher.find()) {

            String numericValue = matcher.group();

            if (!verifiedValues.contains(numericValue)) {
                return false;
            }
        }

        return true;
    }

    private Map<String, String> buildFacts(
            MatchContext context
    ) {

        Map<String, String> facts = new HashMap<>();

        facts.put(
                "current_innings_number",
                String.valueOf(context.currentInnings())
        );

        for (MatchContext.InningsContext innings : context.innings()) {

            String prefix = "innings_" + innings.inningsNumber() + "_";

            facts.put(
                    prefix + "runs",
                    String.valueOf(innings.totalRuns())
            );

            facts.put(
                    prefix + "wickets",
                    String.valueOf(innings.wickets())
            );

            facts.put(
                    prefix + "overs",
                    innings.overs()
            );

            facts.put(
                    prefix + "legal_balls",
                    String.valueOf(innings.legalBalls())
            );

            facts.put(
                    prefix + "run_rate",
                    String.format(
                            java.util.Locale.ROOT,
                            "%.2f",
                            innings.runRate()
                    )
            );

            if (innings.inningsNumber() == context.currentInnings()) {

                facts.put(
                        "current_innings_runs",
                        String.valueOf(innings.totalRuns())
                );

                facts.put(
                        "current_innings_wickets",
                        String.valueOf(innings.wickets())
                );

                facts.put(
                        "current_innings_overs",
                        innings.overs()
                );

                facts.put(
                        "current_innings_legal_balls",
                        String.valueOf(innings.legalBalls())
                );

                facts.put(
                        "current_innings_run_rate",
                        String.format(
                                java.util.Locale.ROOT,
                                "%.2f",
                                innings.runRate()
                        )
                );
            }
        }

        if (!context.recentDeliveries().isEmpty()) {

            MatchContext.DeliveryContext latest =
                    context.recentDeliveries().getLast();

            facts.put(
                    "latest_delivery_runs",
                    String.valueOf(latest.totalRuns())
            );

            facts.put(
                    "latest_delivery_sequence",
                    String.valueOf(latest.sequence())
            );

            facts.put(
                    "latest_delivery_over",
                    String.valueOf(latest.over())
            );
        }

        return facts;
    }
}