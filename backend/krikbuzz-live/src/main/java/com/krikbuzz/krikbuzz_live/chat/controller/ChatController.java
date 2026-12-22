
package com.krikbuzz.krikbuzz_live.chat.controller;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatRequest;
import com.krikbuzz.krikbuzz_live.chat.service.ChatService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public ChatMessageResponse sendMessage(
            @PathVariable UUID matchId,
            @Valid @RequestBody ChatRequest request,
            Authentication authentication
    ) {

        return chatService.sendMessage(
                matchId,
                authentication.getName(),
                request.text()
        );
    }
}
