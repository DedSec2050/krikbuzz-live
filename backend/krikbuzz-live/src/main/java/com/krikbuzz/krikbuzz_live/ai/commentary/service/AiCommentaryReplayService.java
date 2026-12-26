package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryPageResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.ai.commentary.repository.AiCommentaryRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class AiCommentaryReplayService {

    private final AiCommentaryRepository commentaryRepository;
    private final MatchRepository matchRepository;

    public AiCommentaryReplayService(
            AiCommentaryRepository commentaryRepository,
            MatchRepository matchRepository
    ) {
        this.commentaryRepository = commentaryRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional(readOnly = true)
    public List<AiCommentaryWebSocketMessage> getAllAfter(
            UUID matchId,
            long since
    ) {
        validateMatchAndSequence(matchId, since);

        return commentaryRepository.findAfterSequence(
                        matchId,
                        since,
                        PageRequest.of(0, 50_000)
                )
                .stream()
                .map(AiCommentaryResponse::from)
                .map(AiCommentaryWebSocketMessage::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AiCommentaryPageResponse getPageAfter(
            UUID matchId,
            long since,
            int limit
    ) {
        validateMatchAndSequence(matchId, since);

        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit must be between 1 and 100"
            );
        }

        List<AiCommentaryResponse> results =
                commentaryRepository.findAfterSequence(
                                matchId,
                                since,
                                PageRequest.of(0, limit + 1)
                        )
                        .stream()
                        .map(AiCommentaryResponse::from)
                        .toList();

        boolean hasMore = results.size() > limit;

        List<AiCommentaryResponse> page = hasMore
                ? results.subList(0, limit)
                : results;

        long nextSince = page.isEmpty()
                ? since
                : page.getLast().sequence();

        return new AiCommentaryPageResponse(
                page,
                nextSince,
                hasMore
        );
    }

    private void validateMatchAndSequence(
            UUID matchId,
            long since
    ) {
        if (since < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sequence number cannot be negative"
            );
        }

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Match not found"
            );
        }
    }
}