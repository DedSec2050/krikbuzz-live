package com.krikbuzz.krikbuzz_live.match.simulator;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "app.simulator.enabled",
        havingValue = "true"
)
public class SimulatorConfig {
}