package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

@Component
public class RedisBallMessageListener implements MessageListener {

    private static final Logger log =
            LoggerFactory.getLogger(RedisBallMessageListener.class);

    private final ObjectMapper objectMapper;
    private final WebSocketFanoutService fanoutService;

    public RedisBallMessageListener(
            ObjectMapper objectMapper,
            WebSocketFanoutService fanoutService
    ) {
        this.objectMapper = objectMapper;
        this.fanoutService = fanoutService;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            BallResponse ball = objectMapper.readValue(
                    message.getBody(),
                    BallResponse.class
            );

            fanoutService.onRedisBall(ball);

        } catch (Exception exception) {
            log.error("Failed to process Redis ball event", exception);
        }
    }
}