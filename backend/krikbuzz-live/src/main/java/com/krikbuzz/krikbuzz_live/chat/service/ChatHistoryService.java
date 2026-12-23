package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatHistoryResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

@Service
public class ChatHistoryService {

    private static final int HISTORY_LIMIT = 100;

    private final MatchRepository matchRepository;
    private final ChatMessageRepository chatMessageRepository;

    public ChatHistoryService(
            MatchRepository matchRepository,
            ChatMessageRepository chatMessageRepository
    ) {
        this.matchRepository = matchRepository;
        this.chatMessageRepository = chatMessageRepository;
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getChatHistory(UUID matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        var messages = new ArrayList<>(
                chatMessageRepository
                        .findByMatch_IdOrderByCreatedAtDescIdDesc(
                                matchId,
                                PageRequest.of(0, HISTORY_LIMIT)
                        )
                        .stream()
                        .map(ChatMessageResponse::from)
                        .toList()
        );

        Collections.reverse(messages);

        return new ChatHistoryResponse(matchId, messages);
    }
}