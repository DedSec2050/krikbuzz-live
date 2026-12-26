
package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

@Component
public class RedisCommentaryMessageListener implements MessageListener {

    private static final Logger log =
            LoggerFactory.getLogger(RedisCommentaryMessageListener.class);

    private final ObjectMapper objectMapper;
    private final WebSocketSessionRegistry registry;

    public RedisCommentaryMessageListener(
            ObjectMapper objectMapper,
            WebSocketSessionRegistry registry
    ) {
        this.objectMapper = objectMapper;
        this.registry = registry;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            AiCommentaryWebSocketMessage commentary =
                    objectMapper.readValue(
                            message.getBody(),
                            AiCommentaryWebSocketMessage.class
                    );

            if (commentary.commentary() == null
                    || commentary.commentary().matchId() == null) {
                log.warn("Ignoring invalid Redis commentary message");
                return;
            }

            registry.broadcastCommentary(
                    commentary.commentary().matchId(),
                    commentary
            );

        } catch (Exception exception) {
            log.error("Failed to process Redis commentary event", exception);
        }
    }
}
