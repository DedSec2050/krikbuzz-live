package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.event.ChatMessageCreatedEvent;
import com.krikbuzz.krikbuzz_live.websocket.registry.WebSocketSessionRegistry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;

@SpringJUnitConfig(ChatWebSocketFanoutTransactionTest.TestConfig.class)
class ChatWebSocketFanoutTransactionTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private WebSocketSessionRegistry registry;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        clearInvocations(registry);
    }

    @Test
    void shouldBroadcastAfterTransactionCommits() {

        ChatMessageCreatedEvent event = createEvent();

        transactionTemplate.execute(status -> {
            eventPublisher.publishEvent(event);

            verifyNoInteractions(registry);

            return null;
        });

        verify(registry, times(1)).broadcastChat(
                event.message().matchId(),
                com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage.from(
                        event.message()
                )
        );
    }

    @Test
    void shouldNotBroadcastWhenTransactionRollsBack() {

        ChatMessageCreatedEvent event = createEvent();

        transactionTemplate.execute(status -> {
            eventPublisher.publishEvent(event);
            status.setRollbackOnly();

            return null;
        });

        verifyNoInteractions(registry);
    }

    @Test
    void shouldNotBroadcastWhenEventIsPublishedOutsideTransaction() {

        ChatMessageCreatedEvent event = createEvent();

        eventPublisher.publishEvent(event);

        verifyNoInteractions(registry);
    }

    private ChatMessageCreatedEvent createEvent() {

        ChatMessageResponse message = new ChatMessageResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Test Fan",
                "Great match!",
                Instant.now()
        );

        return new ChatMessageCreatedEvent(message);
    }

    @Configuration
    @EnableTransactionManagement
    static class TestConfig {

        @Bean
        DataSource dataSource() {
            DriverManagerDataSource dataSource =
                    new DriverManagerDataSource();

            dataSource.setDriverClassName("org.h2.Driver");
            dataSource.setUrl(
                    "jdbc:h2:mem:chat_events;DB_CLOSE_DELAY=-1"
            );
            dataSource.setUsername("sa");
            dataSource.setPassword("");

            return dataSource;
        }

        @Bean
        PlatformTransactionManager transactionManager(
                DataSource dataSource
        ) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        WebSocketSessionRegistry webSocketSessionRegistry() {
            return mock(WebSocketSessionRegistry.class);
        }

        @Bean
        ChatWebSocketFanoutService chatWebSocketFanoutService(
                WebSocketSessionRegistry registry
        ) {
            return new ChatWebSocketFanoutService(registry);
        }
    }
}