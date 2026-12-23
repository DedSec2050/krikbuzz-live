package com.krikbuzz.krikbuzz_live.ai.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AiCircuitBreakerTest {

    private AiCircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        circuitBreaker = new AiCircuitBreaker(
                3,
                Duration.ofMillis(50)
        );
    }

    @Test
    void shouldExecuteSuccessfullyWhenClosed() {

        String result = circuitBreaker.execute(
                () -> "AI response"
        );

        assertEquals("AI response", result);
        assertEquals("CLOSED", circuitBreaker.getState());
        assertEquals(0, circuitBreaker.getConsecutiveFailures());
    }

    @Test
    void shouldOpenAfterFailureThreshold() {

        for (int i = 0; i < 3; i++) {

            assertThrows(
                    IllegalStateException.class,
                    () -> circuitBreaker.execute(
                            () -> {
                                throw new IllegalStateException(
                                        "Provider unavailable"
                                );
                            }
                    )
            );
        }

        assertEquals("OPEN", circuitBreaker.getState());
    }

    @Test
    void shouldRejectRequestsWhileOpen() {

        for (int i = 0; i < 3; i++) {

            assertThrows(
                    IllegalStateException.class,
                    () -> circuitBreaker.execute(
                            () -> {
                                throw new IllegalStateException("Failure");
                            }
                    )
            );
        }

        assertThrows(
                AiCircuitOpenException.class,
                () -> circuitBreaker.execute(() -> "response")
        );
    }

    @Test
    void shouldRecoverAfterSuccessfulHalfOpenProbe()
            throws InterruptedException {

        for (int i = 0; i < 3; i++) {

            assertThrows(
                    IllegalStateException.class,
                    () -> circuitBreaker.execute(
                            () -> {
                                throw new IllegalStateException("Failure");
                            }
                    )
            );
        }

        Thread.sleep(100);

        String result = circuitBreaker.execute(
                () -> "Recovered"
        );

        assertEquals("Recovered", result);
        assertEquals("CLOSED", circuitBreaker.getState());
        assertEquals(0, circuitBreaker.getConsecutiveFailures());
    }

    @Test
    void shouldReopenAfterFailedHalfOpenProbe()
            throws InterruptedException {

        for (int i = 0; i < 3; i++) {

            assertThrows(
                    IllegalStateException.class,
                    () -> circuitBreaker.execute(
                            () -> {
                                throw new IllegalStateException("Failure");
                            }
                    )
            );
        }

        Thread.sleep(100);

        assertThrows(
                IllegalStateException.class,
                () -> circuitBreaker.execute(
                        () -> {
                            throw new IllegalStateException(
                                    "Still unavailable"
                            );
                        }
                )
        );

        assertEquals("OPEN", circuitBreaker.getState());
    }

    @Test
    void shouldAllowOnlyOneHalfOpenProbe()
            throws InterruptedException {

        for (int i = 0; i < 3; i++) {

            assertThrows(
                    IllegalStateException.class,
                    () -> circuitBreaker.execute(
                            () -> {
                                throw new IllegalStateException("Failure");
                            }
                    )
            );
        }

        Thread.sleep(100);

        AtomicInteger calls = new AtomicInteger();

        String result = circuitBreaker.execute(() -> {
            calls.incrementAndGet();
            return "Recovered";
        });

        assertEquals("Recovered", result);
        assertEquals(1, calls.get());
        assertEquals("CLOSED", circuitBreaker.getState());
    }
}