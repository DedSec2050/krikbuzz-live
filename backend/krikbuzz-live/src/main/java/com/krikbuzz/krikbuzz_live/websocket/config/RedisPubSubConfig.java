
package com.krikbuzz.krikbuzz_live.websocket.config;

import com.krikbuzz.krikbuzz_live.websocket.service.RedisBallMessageListener;
import com.krikbuzz.krikbuzz_live.websocket.service.RedisCommentaryMessageListener;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class RedisPubSubConfig {

    public static final String BALL_CHANNEL = "krikbuzz:match:balls";
    public static final String COMMENTARY_CHANNEL = "krikbuzz:match:commentary";

    @Bean("ballChannelTopic")
    public ChannelTopic ballChannelTopic() {
        return new ChannelTopic(BALL_CHANNEL);
    }

    @Bean("commentaryChannelTopic")
    public ChannelTopic commentaryChannelTopic() {
        return new ChannelTopic(COMMENTARY_CHANNEL);
    }

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisBallMessageListener ballListener,
            RedisCommentaryMessageListener commentaryListener,
            @Qualifier("ballChannelTopic") ChannelTopic ballChannelTopic,
            @Qualifier("commentaryChannelTopic") ChannelTopic commentaryChannelTopic
    ) {
        RedisMessageListenerContainer container =
                new RedisMessageListenerContainer();

        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(ballListener, ballChannelTopic);
        container.addMessageListener(commentaryListener, commentaryChannelTopic);

        return container;
    }
}
