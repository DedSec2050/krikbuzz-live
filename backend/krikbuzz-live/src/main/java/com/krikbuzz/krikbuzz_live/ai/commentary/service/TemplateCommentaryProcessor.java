package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@ConditionalOnProperty(
        prefix = "app.ai.commentary",
        name = "mode",
        havingValue = "template"
)
public class TemplateCommentaryProcessor implements BallCommentaryProcessor {

    private static final String PROVIDER = "built-in-template";
    private static final String DEPLOYMENT = "cricket-commentary-templates-v1";

    private static final List<String> WICKET_TEMPLATES = List.of(
            "A wicket on %2$s's delivery: %3$s is out, with %1$s listed as striker.",
            "%3$s is out off %2$s; %1$s is the recorded striker.",
            "The innings loses a wicket as %3$s departs off %2$s's bowling; %1$s was on strike.",
            "%2$s's delivery brings a wicket: %3$s is dismissed and %1$s is the striker.",
            "A breakthrough for the bowling side: %3$s is dismissed while %1$s faces %2$s.",
            "The wicket column changes as %3$s is dismissed off %2$s; %1$s faced the ball."
    );

    private static final List<String> SIX_TEMPLATES = List.of(
            "%1$s scores six off the bat from %2$s.",
            "Six runs off the bat for %1$s against %2$s.",
            "%2$s concedes six off the bat to %1$s.",
            "A six off the bat from %1$s against %2$s; the delivery adds six.",
            "%1$s gets six off the bat from %2$s.",
            "Six off the bat: %1$s scores against %2$s."
    );

    private static final List<String> FOUR_TEMPLATES = List.of(
            "%1$s finds four off %2$s, with four runs coming from the bat.",
            "Four runs off the bat for %1$s against %2$s.",
            "%2$s concedes four off the bat to %1$s.",
            "%1$s adds four off the bat from %2$s's delivery.",
            "Four runs are added off the bat by %1$s against %2$s.",
            "Four off the bat: %1$s scores against %2$s."
    );

    private static final List<String> RUN_TEMPLATES = List.of(
            "%1$s gets %3$d run%4$s off %2$s, all from the bat.",
            "%2$s concedes %3$d run%4$s off the bat to %1$s.",
            "%1$s adds %3$d run%4$s against %2$s on this delivery.",
            "%3$d run%4$s off the bat for %1$s from %2$s's delivery.",
            "%1$s and the batting side collect %3$d run%4$s off %2$s.",
            "The score moves by %3$d run%4$s off the bat as %1$s faces %2$s.",
            "%2$s to %1$s: %3$d run%4$s added from the bat.",
            "%1$s picks up %3$d run%4$s off %2$s; the delivery is recorded."
    );

    private static final List<String> EXTRA_TEMPLATES = List.of(
            "An extras-only delivery from %2$s to %1$s adds %3$d run%4$s to the total.",
            "%2$s concedes %3$d extra run%4$s while bowling to %1$s.",
            "%1$s faces %2$s as %3$d extra run%4$s are added; none come off the bat.",
            "The total gains %3$d extra run%4$s from %2$s's delivery to %1$s.",
            "%3$d extra run%4$s conceded by %2$s while %1$s was on strike.",
            "Extras add %3$d run%4$s for the batting side from %2$s to %1$s."
    );

    private static final List<String> DOT_TEMPLATES = List.of(
            "%2$s keeps %1$s scoreless on this delivery; no runs are added.",
            "No run for %1$s off %2$s: the delivery is a dot ball.",
            "%2$s to %1$s, and the score stays unchanged for this ball.",
            "%1$s cannot add to the total against %2$s; a dot ball.",
            "A scoreless delivery from %2$s to %1$s keeps the total as it was.",
            "%2$s completes a wicketless dot ball to %1$s; no runs added."
    );

    @Override
    public String generate(BallResponse ball) {
        String striker = ball.striker();
        String bowler = ball.bowler();

        if (ball.wicketType() != null) {
            String dismissedBatter = ball.dismissedBatter() == null
                    || ball.dismissedBatter().isBlank()
                    ? striker
                    : ball.dismissedBatter();
            return select(WICKET_TEMPLATES, ball).formatted(
                    striker,
                    bowler,
                    dismissedBatter
            );
        }

        if (ball.runsOffBat() == 6) {
            return select(SIX_TEMPLATES, ball).formatted(striker, bowler);
        }

        if (ball.runsOffBat() == 4) {
            return select(FOUR_TEMPLATES, ball).formatted(striker, bowler);
        }

        if (ball.runsOffBat() > 0) {
            return select(RUN_TEMPLATES, ball).formatted(
                    striker,
                    bowler,
                    ball.runsOffBat(),
                    ball.runsOffBat() == 1 ? "" : "s"
            );
        }

        if (ball.extras() > 0) {
            return select(EXTRA_TEMPLATES, ball).formatted(
                    striker,
                    bowler,
                    ball.extras(),
                    ball.extras() == 1 ? "" : "s"
            );
        }

        return select(DOT_TEMPLATES, ball).formatted(striker, bowler);
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public String deployment() {
        return DEPLOYMENT;
    }

    @Override
    public boolean usesAi() {
        return false;
    }

    private String select(List<String> templates, BallResponse ball) {
        int index = Math.floorMod(Long.hashCode(ball.seq()), templates.size());
        return templates.get(index);
    }
}
