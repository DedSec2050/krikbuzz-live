
package com.krikbuzz.krikbuzz_live.chat.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class ChatRateLimiter {

    private static final String KEY_PREFIX = "chat:rate-limit:";

    private static final DefaultRedisScript<String> TOKEN_BUCKET_SCRIPT =
            new DefaultRedisScript<>();

    static {
        TOKEN_BUCKET_SCRIPT.setResultType(String.class);

        TOKEN_BUCKET_SCRIPT.setScriptText("""
            local key = KEYS[1]

            local capacity = 5
            local refill_interval_ms = 2000
            local ttl_ms = 30000

            local time = redis.call('TIME')
            local now = tonumber(time[1]) * 1000
                      + math.floor(tonumber(time[2]) / 1000)

            local bucket = redis.call('HMGET', key, 'tokens', 'last')

            local tokens = tonumber(bucket[1])
            local last = tonumber(bucket[2])

            if tokens == nil then
                tokens = capacity
                last = now
            end

            local elapsed = math.max(0, now - last)

            tokens = math.min(
                capacity,
                tokens + (elapsed / refill_interval_ms)
            )

            local allowed = 0
            local retry_ms = 0

            if tokens >= 1 then
                tokens = tokens - 1
                allowed = 1
            else
                retry_ms = math.ceil(
                    (1 - tokens) * refill_interval_ms
                )
            end

            redis.call(
                'HSET',
                key,
                'tokens', tokens,
                'last', now
            )

            redis.call('PEXPIRE', key, ttl_ms)

            return tostring(allowed)
                .. ':'
                .. tostring(math.floor(tokens))
                .. ':'
                .. tostring(retry_ms)
            """);
    }

    private final StringRedisTemplate redisTemplate;

    public ChatRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void checkLimit(UUID matchId, UUID userId) {

        String key = KEY_PREFIX + matchId + ":" + userId;

        try {
            String result = redisTemplate.execute(
                    TOKEN_BUCKET_SCRIPT,
                    List.of(key)
            );

            if (result == null) {
                throw new IllegalStateException(
                        "Redis returned an empty rate-limit result"
                );
            }

            String[] values = result.split(":");

            if (values.length != 3) {
                throw new IllegalStateException(
                        "Invalid rate-limit response"
                );
            }

            boolean allowed = "1".equals(values[0]);

            if (!allowed) {
                long retryAfterMs = Long.parseLong(values[2]);

                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Chat rate limit exceeded. Try again in "
                                + retryAfterMs + " ms."
                );
            }

        } catch (ResponseStatusException exception) {
            throw exception;

        } catch (DataAccessException | IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chat rate limiter is temporarily unavailable",
                    exception
            );
        }
    }
}
