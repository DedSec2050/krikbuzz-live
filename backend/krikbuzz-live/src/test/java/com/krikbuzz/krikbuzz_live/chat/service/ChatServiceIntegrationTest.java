
package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.KrikbuzzLiveApplication;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.moderation.AiModerationProvider;
import com.krikbuzz.krikbuzz_live.chat.moderation.ModerationResult;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest(
        classes = KrikbuzzLiveApplication.class,
        properties = {
        "app.simulator.enabled=false",
        "app.bootstrap-admin.email=chat-test-admin@krikbuzz.local",
        "app.bootstrap-admin.password=ChatTestAdminPassword123!",
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.moderation.azure.enabled=false"
})
// @Import(ChatService.class)
@Testcontainers(disabledWithoutDocker = true)
class ChatServiceIntegrationTest {

    private static final String ADMIN_EMAIL =
            "chat-test-admin@krikbuzz.local";

	@Autowired
	private ChatHistoryService chatHistoryService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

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
    // Ignore the resource leak warning for the redis and postgres containers. 
    // Testcontainers manages their lifecycle and will clean them up after tests.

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

    @MockitoBean
    private AiModerationProvider moderationProvider;

    private UUID matchId;

    @BeforeEach
    void setUp() {
        chatMessageRepository.deleteAll();

        when(moderationProvider.moderate(anyString()))
                .thenReturn(new ModerationResult(true, List.of()));

        Match match = new Match(
                "India",
                "Australia",
                "Test Stadium"
        );

        matchId = matchRepository.saveAndFlush(match).getId();
    }

    @Test
    void shouldPersistApprovedChatMessage() {

        ChatMessageResponse response = chatService.sendMessage(
                matchId,
                ADMIN_EMAIL,
                "  Great match!  "
        );

        assertNotNull(response);
        assertEquals(matchId, response.matchId());
        assertEquals("Great match!", response.text());

        assertEquals(1, chatMessageRepository.count());

        verify(moderationProvider).moderate("Great match!");
    }

    @Test
    void shouldRejectModeratedMessageWithoutPersisting() {

        when(moderationProvider.moderate("abusive message"))
                .thenReturn(
                        new ModerationResult(
                                false,
                                List.of("Hate")
                        )
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(
                        matchId,
                        ADMIN_EMAIL,
                        "abusive message"
                )
        );

        assertEquals(
                HttpStatus.UNPROCESSABLE_CONTENT,
                exception.getStatusCode()
        );

        assertEquals(0, chatMessageRepository.count());

        verify(moderationProvider).moderate("abusive message");
    }

    @Test
    void shouldEnforceRedisTokenBucketLimit() {

        for (int i = 1; i <= 5; i++) {

            ChatMessageResponse response = chatService.sendMessage(
                    matchId,
                    ADMIN_EMAIL,
                    "Message " + i
            );

            assertNotNull(response);
        }

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(
                        matchId,
                        ADMIN_EMAIL,
                        "Message 6"
                )
        );

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                exception.getStatusCode()
        );

        assertEquals(5, chatMessageRepository.count());

        verify(moderationProvider, times(5))
                .moderate(anyString());
    }

	@Test
	void shouldReturnEmptyHistoryWhenNoMessagesExist() {

		var response = chatHistoryService.getChatHistory(matchId);

		assertEquals(matchId, response.matchId());
		assertTrue(response.messages().isEmpty());
	}

	@Test
	void shouldReturnAllMessagesWhenBelowHistoryLimit() {

		insertMessages(50);

		var response = chatHistoryService.getChatHistory(matchId);

		assertEquals(50, response.messages().size());

		assertEquals("Message 1", response.messages().get(0).text());
		assertEquals("Message 50", response.messages().get(49).text());
	}

	@Test
	void shouldReturnLatest100MessagesInChronologicalOrder() {

		insertMessages(150);

		var response = chatHistoryService.getChatHistory(matchId);

		assertEquals(100, response.messages().size());

		assertEquals("Message 51", response.messages().get(0).text());
		assertEquals("Message 150", response.messages().get(99).text());

		for (int i = 0; i < 100; i++) {
			assertEquals(
					"Message " + (i + 51),
					response.messages().get(i).text()
			);
		}
	}

	@Test
	void shouldReturnNotFoundForUnknownMatch() {

		UUID unknownMatchId = UUID.randomUUID();

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> chatHistoryService.getChatHistory(unknownMatchId)
		);

		assertEquals(
				HttpStatus.NOT_FOUND,
				exception.getStatusCode()
		);
	}
	// JavaDoc: Inserts a specified number of chat messages into the database for testing purposes.
	private void insertMessages(int count) {

		UUID userId = userRepository.findByEmail(ADMIN_EMAIL)
				.orElseThrow()
				.getId();

		Instant baseTime = Instant.parse("2026-12-01T10:00:00Z");

		for (int i = 1; i <= count; i++) {

			UUID messageId = UUID.randomUUID();

			Instant createdAt = baseTime.plusSeconds(i);

			jdbcTemplate.update("""
					INSERT INTO chat_messages (
						id,
						match_id,
						user_id,
						message_text,
						created_at
					)
					VALUES (?, ?, ?, ?, ?)
					""",
					messageId,
					matchId,
					userId,
					"Message " + i,
					Timestamp.from(createdAt)
			);
		}
	}
}
