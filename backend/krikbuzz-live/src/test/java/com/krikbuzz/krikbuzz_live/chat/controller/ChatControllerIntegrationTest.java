
package com.krikbuzz.krikbuzz_live.chat.controller;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatHistoryResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.service.ChatHistoryService;
import com.krikbuzz.krikbuzz_live.chat.service.ChatService;
import com.krikbuzz.krikbuzz_live.identity.security.SecurityConfig;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class)
@Import(SecurityConfig.class)
class ChatControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    @MockitoBean
    private ChatHistoryService chatHistoryService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private UUID matchId;
    private UUID messageId;
    private UUID userId;

    private ChatMessageResponse messageResponse;

    @BeforeEach
    void setUp() {

        matchId = UUID.randomUUID();
        messageId = UUID.randomUUID();
        userId = UUID.randomUUID();

        messageResponse = new ChatMessageResponse(
                messageId,
                matchId,
                userId,
                "Test Fan",
                "Great match!",
                Instant.now()
        );
    }

    // -----------------------------------------
    // POST /api/matches/{matchId}/chat
    // -----------------------------------------

    @Test
    @WithMockUser(
            username = "fan@example.com",
            roles = "FAN"
    )
    void shouldSendChatMessage() throws Exception {

        when(chatService.sendMessage(
                eq(matchId),
                eq("fan@example.com"),
                eq("Great match!")
        )).thenReturn(messageResponse);

        mockMvc.perform(post("/api/matches/{matchId}/chat", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Great match!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(messageId.toString()))
                .andExpect(jsonPath("$.matchId").value(matchId.toString()))
                .andExpect(jsonPath("$.userName").value("Test Fan"))
                .andExpect(jsonPath("$.text").value("Great match!"));

        verify(chatService).sendMessage(
                matchId,
                "fan@example.com",
                "Great match!"
        );
    }

    @Test
    void shouldRejectUnauthenticatedChatRequest() throws Exception {

        mockMvc.perform(post("/api/matches/{matchId}/chat", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Great match!"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(chatService);
    }

    @Test
    @WithMockUser(
            username = "admin@example.com",
            roles = "ADMIN"
    )
    void shouldRejectAdminChatMessage() throws Exception {

        mockMvc.perform(post("/api/matches/{matchId}/chat", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Great match!"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(chatService);
    }

    @Test
    @WithMockUser(
            username = "fan@example.com",
            roles = "FAN"
    )
    void shouldRejectBlankMessage() throws Exception {

        mockMvc.perform(post("/api/matches/{matchId}/chat", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chatService);
    }

    @Test
    @WithMockUser(
            username = "fan@example.com",
            roles = "FAN"
    )
    void shouldRejectMessageExceeding2000Characters() throws Exception {

        String longMessage = "a".repeat(2001);

        mockMvc.perform(post("/api/matches/{matchId}/chat", matchId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text": "%s"}
                                """.formatted(longMessage)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chatService);
    }

    // -----------------------------------------
    // GET /api/matches/{matchId}/chat
    // -----------------------------------------

    @Test
    @WithMockUser(
            username = "fan@example.com",
            roles = "FAN"
    )
    void shouldReturnChatHistory() throws Exception {

        ChatHistoryResponse historyResponse =
                new ChatHistoryResponse(
                        matchId,
                        List.of(messageResponse)
                );

        when(chatHistoryService.getChatHistory(matchId))
                .thenReturn(historyResponse);

        mockMvc.perform(get("/api/matches/{matchId}/chat", matchId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId.toString()))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].text")
                        .value("Great match!"));

        verify(chatHistoryService).getChatHistory(matchId);
    }

    @Test
    @WithMockUser(
            username = "admin@example.com",
            roles = "ADMIN"
    )
    void shouldAllowAdminToReadChatHistory() throws Exception {

        when(chatHistoryService.getChatHistory(matchId))
                .thenReturn(new ChatHistoryResponse(
                        matchId,
                        List.of(messageResponse)
                ));

        mockMvc.perform(get("/api/matches/{matchId}/chat", matchId))
                .andExpect(status().isOk());

        verify(chatHistoryService).getChatHistory(matchId);
    }

    @Test
    void shouldRejectUnauthenticatedChatHistoryRequest()
            throws Exception {

        mockMvc.perform(get("/api/matches/{matchId}/chat", matchId))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(chatHistoryService);
    }
}
