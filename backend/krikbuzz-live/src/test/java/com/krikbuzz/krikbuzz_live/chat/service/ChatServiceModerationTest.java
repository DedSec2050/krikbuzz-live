package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.moderation.AiModerationProvider;
import com.krikbuzz.krikbuzz_live.chat.moderation.ModerationResult;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceModerationIntegrationTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatRateLimiter chatRateLimiter;

    @Mock
    private AiModerationProvider moderationProvider;

    @Mock
    private ChatMessagePersistenceService persistenceService;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private User user;

    private ChatService chatService;

    private UUID matchId;
    private UUID userId;
    private ChatMessageResponse messageResponse;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(
                matchRepository,
                userRepository,
                chatRateLimiter,
                moderationProvider,
                persistenceService,
                chatMessageRepository
        );

        matchId = UUID.randomUUID();
        userId = UUID.randomUUID();

        messageResponse = new ChatMessageResponse(
                UUID.randomUUID(),
                matchId,
                userId,
                "Test Fan",
                "Great match!",
                Instant.now()
        );
    }

    // 1. Approved messages are persisted
    @Test
    void shouldPersistApprovedMessage() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(userId);
        when(moderationProvider.moderate("Great match!"))
                .thenReturn(new ModerationResult(true, List.of()));
        when(persistenceService.saveApprovedMessage(matchId, userId, "Great match!"))
                .thenReturn(messageResponse);

        ChatMessageResponse response = chatService.sendMessage(
                matchId,
                "fan@example.com",
                "Great match!"
        );

        assertNotNull(response);
        assertEquals(messageResponse.id(), response.id());
        assertEquals("Great match!", response.text());

        verify(chatRateLimiter).checkLimit(matchId, userId);
        verify(moderationProvider).moderate("Great match!");
        verify(persistenceService).saveApprovedMessage(matchId, userId, "Great match!");
    }

    @Test
    void shouldNormalizeEmailAndWhitespaceBeforeModeration() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(userId);
        when(moderationProvider.moderate("Great match!"))
                .thenReturn(new ModerationResult(true, List.of()));
        when(persistenceService.saveApprovedMessage(matchId, userId, "Great match!"))
                .thenReturn(messageResponse);

        ChatMessageResponse response = chatService.sendMessage(
                matchId,
                "FAN@EXAMPLE.COM",
                "   Great match!   "
        );

        assertEquals("Great match!", response.text());
        verify(userRepository).findByEmail("fan@example.com");
        verify(moderationProvider).moderate("Great match!");
        verify(persistenceService).saveApprovedMessage(matchId, userId, "Great match!");
    }

    // 2. Rejected messages return HTTP 422 and are not persisted
    @Test
    void shouldRejectMessageWith422AndNotPersistWhenModerationFails() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(userId);
        when(moderationProvider.moderate("Abusive message"))
                .thenReturn(new ModerationResult(false, List.of("Hate")));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(matchId, "fan@example.com", "Abusive message")
        );

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, ex.getStatusCode());
        verify(chatRateLimiter).checkLimit(matchId, userId);
        verify(moderationProvider).moderate("Abusive message");
        verifyNoInteractions(persistenceService);
    }

    // 3. Azure moderation failures return HTTP 503 (or propagate) and are not persisted
    @Test
    void shouldNotPersistWhenAzureModerationFails() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(userId);

        RuntimeException azureFailure = new RuntimeException("Azure Content Safety timeout");
        when(moderationProvider.moderate("Great match!")).thenThrow(azureFailure);

        Throwable thrown = assertThrows(
                Throwable.class,
                () -> chatService.sendMessage(matchId, "fan@example.com", "Great match!")
        );

        if (thrown instanceof ResponseStatusException rse) {
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, rse.getStatusCode());
        } else {
            assertSame(azureFailure, thrown);
        }

        verify(moderationProvider).moderate("Great match!");
        verifyNoInteractions(persistenceService);
    }

    // 4. Rate-limited messages never reach moderation
    @Test
    void shouldNotModerateWhenRateLimitIsExceeded() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(userId);

        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded"))
                .when(chatRateLimiter).checkLimit(matchId, userId);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(matchId, "fan@example.com", "Great match!")
        );

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        verifyNoInteractions(moderationProvider, persistenceService);
    }

    // 5. Unknown matches and users are rejected before moderation
    @Test
    void shouldRejectUnknownMatchBeforeModeration() {
        when(matchRepository.existsById(matchId)).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(matchId, "fan@example.com", "Great match!")
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(userRepository, chatRateLimiter, moderationProvider, persistenceService);
    }

    @Test
    void shouldRejectUnknownUserBeforeModeration() {
        when(matchRepository.existsById(matchId)).thenReturn(true);
        when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage(matchId, "fan@example.com", "Great match!")
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(chatRateLimiter, moderationProvider, persistenceService);
    }
}