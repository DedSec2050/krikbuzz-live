
package com.krikbuzz.krikbuzz_live.chat.service;

import com.krikbuzz.krikbuzz_live.chat.dto.ChatHistoryResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.moderation.AiModerationProvider;
import com.krikbuzz.krikbuzz_live.chat.moderation.ModerationResult;
import com.krikbuzz.krikbuzz_live.chat.repository.ChatMessageRepository;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatRateLimiter chatRateLimiter;
    private final AiModerationProvider moderationProvider;
    private final ChatMessagePersistenceService persistenceService;
    private final ChatMessageRepository chatMessageRepository;

    public ChatService(
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatRateLimiter chatRateLimiter,
            AiModerationProvider moderationProvider,
            ChatMessagePersistenceService persistenceService,
			ChatMessageRepository chatMessageRepository
    ) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatRateLimiter = chatRateLimiter;
        this.moderationProvider = moderationProvider;
        this.persistenceService = persistenceService;
		this.chatMessageRepository = chatMessageRepository;
    }

    public ChatMessageResponse sendMessage(
            UUID matchId,
            String email,
            String text
    ) {

        var matchExists = matchRepository.existsById(matchId);

        if (!matchExists) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }

        var user = userRepository.findByEmail(
                email.toLowerCase(Locale.ROOT)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
        ));

        String normalizedText = text.trim();

        chatRateLimiter.checkLimit(matchId, user.getId());

        ModerationResult moderation =
                moderationProvider.moderate(normalizedText);

        if (!moderation.approved()) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "Message rejected by content moderation"
            );
        }

        return persistenceService.saveApprovedMessage(
                matchId,
                user.getId(),
                normalizedText
        );
    }

	@Transactional(readOnly = true)
	public ChatHistoryResponse getChatHistory(UUID matchId) {

		if (!matchRepository.existsById(matchId)) {
			throw new ResponseStatusException(
					HttpStatus.NOT_FOUND,
					"Match not found"
			);
		}

		var messages = chatMessageRepository
				.findByMatch_IdOrderByCreatedAtAsc(
						matchId,
						org.springframework.data.domain.PageRequest.of(
								0,
								100
						)
				)
				.stream()
				.map(ChatMessageResponse::from)
				.toList();

		return new ChatHistoryResponse(matchId, messages);
	}
}
