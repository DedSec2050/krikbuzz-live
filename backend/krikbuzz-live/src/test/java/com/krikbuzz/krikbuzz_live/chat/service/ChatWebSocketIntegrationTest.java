package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.KrikbuzzLiveApplication;
import com.krikbuzz.krikbuzz_live.chat.moderation.AiModerationProvider;
import com.krikbuzz.krikbuzz_live.chat.moderation.ModerationResult;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.identity.security.JwtService;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = KrikbuzzLiveApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.simulator.enabled=false",
                "app.bootstrap-admin.email=chat-test-admin@krikbuzz.local",
                "app.bootstrap-admin.password=ChatTestAdminPassword123!",
                "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "app.moderation.azure.enabled=false"
        }
)
@Testcontainers(disabledWithoutDocker = true)
class ChatWebSocketIntegrationTest {

    private static final String ADMIN_EMAIL =
            "chat-test-admin@krikbuzz.local";

    @LocalServerPort
    private int port;

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18-alpine")
                    .withDatabaseName("krikbuzz_test")
                    .withUsername("test")
                    .withPassword("test");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    DockerImageName.parse("redis:7-alpine")
            ).withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {

        registry.add(
                "spring.datasource.url",
                POSTGRES::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                POSTGRES::getUsername
        );

        registry.add(
                "spring.datasource.password",
                POSTGRES::getPassword
        );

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
    private ChatService chatService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AiModerationProvider moderationProvider;

    @Test
    void authenticatedFanShouldReceivePersistedChatMessage()
            throws Exception {

        when(moderationProvider.moderate(anyString()))
                .thenReturn(new ModerationResult(true, List.of()));

        User admin = userRepository.findByEmail(ADMIN_EMAIL)
                .orElseThrow();

        Match match = matchRepository.saveAndFlush(
                new Match(
                        "India",
                        "Australia",
                        "Test Stadium"
                )
        );

        UUID matchId = match.getId();

        String token = jwtService.generateToken(admin);

        BlockingQueue<String> receivedMessages =
                new LinkedBlockingQueue<>();

        TextWebSocketHandler handler = new TextWebSocketHandler() {

            @Override
            protected void handleTextMessage(
                    WebSocketSession session,
                    TextMessage message
            ) {
                receivedMessages.offer(message.getPayload());
            }
        };

        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();

        headers.setSecWebSocketProtocol(
                List.of(
                        "krikbuzz",
                        "bearer." + token
                )
        );

        URI uri = URI.create(
                "ws://localhost:" + port
                        + "/ws?matchId=" + matchId
                        + "&since=0"
        );

        StandardWebSocketClient client =
                new StandardWebSocketClient();

        WebSocketSession session = client.execute(
                handler,
                headers,
                uri
        ).get(10, TimeUnit.SECONDS);

        try {

            assertTrue(session.isOpen());

            var response = chatService.sendMessage(
                    matchId,
                    ADMIN_EMAIL,
                    "Integration test chat message"
            );

            assertNotNull(response);

            String payload = receivedMessages.poll(
                    5,
                    TimeUnit.SECONDS
            );

            assertNotNull(
                    payload,
                    "Connected WebSocket client did not receive chat message"
            );

            assertTrue(payload.contains("\"type\":\"chat\""));
            assertTrue(
                    payload.contains("Integration test chat message")
            );

            assertEquals(1, chatMessageRepository.count());

        } finally {

            if (session.isOpen()) {
                session.close();
            }
        }
    }

    @Test
    void shouldRejectWebSocketConnectionWithoutJwt()
            throws Exception {

        Match match = matchRepository.saveAndFlush(
                new Match(
                        "India",
                        "Australia",
                        "Test Stadium"
                )
        );

        URI uri = URI.create(
                "ws://localhost:" + port
                        + "/ws?matchId=" + match.getId()
                        + "&since=0"
        );

        StandardWebSocketClient client =
                new StandardWebSocketClient();

        TextWebSocketHandler handler = new TextWebSocketHandler();

        assertThrows(
                ExecutionException.class,
                () -> client.execute(
                        handler,
                        new WebSocketHttpHeaders(),
                        uri
                ).get(10, TimeUnit.SECONDS)
        );
    }
}