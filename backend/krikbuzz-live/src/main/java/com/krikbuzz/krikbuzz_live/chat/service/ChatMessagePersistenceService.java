
package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.entity.ChatMessage;
import com.krikbuzz.krikbuzz_live.chat.event.ChatMessageCreatedEvent;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ChatMessagePersistenceService {

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ApplicationEventPublisher eventPublisher;
    
    public ChatMessagePersistenceService(
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatMessageRepository chatMessageRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ChatMessageResponse saveApprovedMessage(
            UUID matchId,
            UUID userId,
            String text
    ) {

        var match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        var user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        ChatMessage message = new ChatMessage(match, user, text);

        ChatMessage savedMessage =
                chatMessageRepository.save(message);

        ChatMessageResponse response = ChatMessageResponse.from(savedMessage);

        eventPublisher.publishEvent(
                new ChatMessageCreatedEvent(response)
        );

        return ChatMessageResponse.from(savedMessage);
    }
}
