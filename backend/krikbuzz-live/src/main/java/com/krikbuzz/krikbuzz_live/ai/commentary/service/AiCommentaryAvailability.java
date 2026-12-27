package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import org.springframework.stereotype.Component;

@Component
public class AiCommentaryAvailability {

    private volatile boolean available = true;

    public boolean isAvailable() {
        return available;
    }

    public void markAvailable() {
        available = true;
    }

    public void markUnavailable() {
        available = false;
    }
}
