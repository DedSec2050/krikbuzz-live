package com.krikbuzz.krikbuzz_live.ai.common;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.Callable;

@Component
public class AiCircuitBreaker {

    private enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    // private static final int FAILURE_THRESHOLD = 5;

    // private static final long OPEN_DURATION_MS =
    //         Duration.ofSeconds(30).toMillis();

    private State state = State.CLOSED;

    private int consecutiveFailures;

    private long openedAt;

    private boolean probeInProgress;

    private final int failureThreshold;
    private final long openDurationMs;

    public AiCircuitBreaker() {
        this(5, Duration.ofSeconds(30));
    }

    AiCircuitBreaker(int failureThreshold, Duration openDuration) {

        if (failureThreshold <= 0 || openDuration.isNegative()
                || openDuration.isZero()) {
            throw new IllegalArgumentException(
                    "Invalid circuit breaker configuration"
            );
        }

        this.failureThreshold = failureThreshold;
        this.openDurationMs = openDuration.toMillis();
    }

    public <T> T execute(Callable<T> operation) {

        beforeCall();

        try {

            T result = operation.call();

            recordSuccess();

            return result;

        } catch (Exception exception) {

            recordFailure();

            if (exception instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }

            throw new AiOperationException(
                    "AI operation failed",
                    exception
            );
        }
    }

    private synchronized void beforeCall() {

        if (state == State.OPEN) {

            long elapsed = System.currentTimeMillis() - openedAt;

            if (elapsed < openDurationMs) {
                throw new AiCircuitOpenException(
                        "AI provider circuit is open"
                );
            }

            state = State.HALF_OPEN;
            probeInProgress = false;
        }

        if (state == State.HALF_OPEN) {

            if (probeInProgress) {
                throw new AiCircuitOpenException(
                        "AI provider recovery probe is already running"
                );
            }

            probeInProgress = true;
        }
    }

    private synchronized void recordSuccess() {

        if (state == State.OPEN) {
            return;
        }

        state = State.CLOSED;
        consecutiveFailures = 0;
        probeInProgress = false;
        openedAt = 0;
    }

    private synchronized void recordFailure() {

        consecutiveFailures++;

        if (state == State.HALF_OPEN
                || consecutiveFailures >= failureThreshold) {

            state = State.OPEN;
            openedAt = System.currentTimeMillis();
            probeInProgress = false;
        }
    }

    public synchronized String getState() {
        return state.name();
    }

    public synchronized int getConsecutiveFailures() {
        return consecutiveFailures;
    }
}