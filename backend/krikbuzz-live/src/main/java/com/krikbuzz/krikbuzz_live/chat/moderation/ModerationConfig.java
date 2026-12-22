
package com.krikbuzz.krikbuzz_live.chat.moderation;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ModerationConfig {

    @Bean
    @ConditionalOnMissingBean(AiModerationProvider.class)
    public AiModerationProvider unavailableModerationProvider() {

        return text -> {
            throw new ModerationUnavailableException(
                    "AI moderation provider is not configured"
            );
        };
    }
}
