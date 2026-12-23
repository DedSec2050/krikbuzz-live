package com.krikbuzz.krikbuzz_live.ai.common;

public class AiOperationException extends RuntimeException {

    public AiOperationException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}