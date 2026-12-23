
package com.krikbuzz.krikbuzz_live.chat.service;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(
        classes = ChatRateLimiterIntegrationTest.RedisTestApplication.class
)
class ChatRateLimiterIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    DockerImageName.parse("redis:7-alpine")
            ).withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.data.redis.host",
                REDIS::getHost
        );

        registry.add(
                "spring.data.redis.port",
                () -> REDIS.getMappedPort(6379)
        );

        registry.add(
                "spring.data.redis.password",
                () -> ""
        );
    }

    @Autowired
    private ChatRateLimiter chatRateLimiter;

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(ChatRateLimiter.class)
    static class RedisTestApplication {
    }

    @Test
    void shouldAllowExactlyFiveOfTwentyConcurrentRequests()
            throws Exception {

        UUID matchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        int requestCount = 20;

        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(requestCount);

        try {
            List<Future<Boolean>> futures = new ArrayList<>();

            for (int i = 0; i < requestCount; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Concurrent test start timed out"
                        );
                    }

                    try {
                        chatRateLimiter.checkLimit(matchId, userId);
                        return true;

                    } catch (ResponseStatusException exception) {

                        if (exception.getStatusCode().value()
                                == HttpStatus.TOO_MANY_REQUESTS.value()) {
                            return false;
                        }

                        throw exception;
                    }
                }));
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Not all workers became ready"
            );

            start.countDown();

            int accepted = 0;
            int rejected = 0;

            for (Future<Boolean> future : futures) {

                if (future.get(10, TimeUnit.SECONDS)) {
                    accepted++;
                } else {
                    rejected++;
                }
            }

            assertEquals(5, accepted);
            assertEquals(15, rejected);

        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS)
            );
        }
    }

    @Test
    void shouldMaintainIndependentBucketsForDifferentUsers() {

        UUID matchId = UUID.randomUUID();

        UUID firstUser = UUID.randomUUID();
        UUID secondUser = UUID.randomUUID();

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(
                    () -> chatRateLimiter.checkLimit(matchId, firstUser)
            );

            assertDoesNotThrow(
                    () -> chatRateLimiter.checkLimit(matchId, secondUser)
            );
        }

        assertRateLimited(matchId, firstUser);
        assertRateLimited(matchId, secondUser);
    }

    @Test
    void shouldMaintainIndependentBucketsForDifferentMatches() {

        UUID userId = UUID.randomUUID();

        UUID firstMatch = UUID.randomUUID();
        UUID secondMatch = UUID.randomUUID();

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(
                    () -> chatRateLimiter.checkLimit(firstMatch, userId)
            );
        }

        assertRateLimited(firstMatch, userId);

        assertDoesNotThrow(
                () -> chatRateLimiter.checkLimit(secondMatch, userId)
        );
    }

    @Test
    void shouldAllowRequestAfterTokenRefill()
            throws InterruptedException {

        UUID matchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        for (int i = 0; i < 5; i++) {
            chatRateLimiter.checkLimit(matchId, userId);
        }

        assertRateLimited(matchId, userId);

        // Wait long enough for one token to refill.
        Thread.sleep(2300);

        assertDoesNotThrow(
                () -> chatRateLimiter.checkLimit(matchId, userId)
        );
    }

    private void assertRateLimited(UUID matchId, UUID userId) {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> chatRateLimiter.checkLimit(matchId, userId)
                );

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                exception.getStatusCode()
        );
    }
}
