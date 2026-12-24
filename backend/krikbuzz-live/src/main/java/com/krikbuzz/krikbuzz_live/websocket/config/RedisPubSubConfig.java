package com.krikbuzz.krikbuzz_live.websocket.config;

import com.krikbuzz.krikbuzz_live.websocket.service.RedisBallMessageListener;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class RedisPubSubConfig {

    public static final String BALL_CHANNEL =
            "krikbuzz:match:balls";

    @Bean
    public ChannelTopic ballChannelTopic() {
        return new ChannelTopic(BALL_CHANNEL);
    }

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisBallMessageListener listener,
            ChannelTopic ballChannelTopic
    ) {
        RedisMessageListenerContainer container =
                new RedisMessageListenerContainer();

        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(listener, ballChannelTopic);

        return container;
    }
}