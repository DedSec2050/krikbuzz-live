package com.krikbuzz.krikbuzz_live.match.simulator;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "app.simulator.enabled",
        havingValue = "true"
)
public class DemoMatchStartup implements ApplicationRunner {

    private final DemoMatchInitializer initializer;

    public DemoMatchStartup(DemoMatchInitializer initializer) {
        this.initializer = initializer;
    }

    @Override
    public void run(ApplicationArguments args) {
        initializer.initialize();
    }
}