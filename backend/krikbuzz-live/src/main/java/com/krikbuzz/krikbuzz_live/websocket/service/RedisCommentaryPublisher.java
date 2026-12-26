
package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.websocket.config.RedisPubSubConfig;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

@Component
public class RedisCommentaryPublisher {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisCommentaryPublisher(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(AiCommentaryWebSocketMessage message) {
        String payload = objectMapper.writeValueAsString(message);

        redisTemplate.convertAndSend(
                RedisPubSubConfig.COMMENTARY_CHANNEL,
                payload
        );
    }
}
