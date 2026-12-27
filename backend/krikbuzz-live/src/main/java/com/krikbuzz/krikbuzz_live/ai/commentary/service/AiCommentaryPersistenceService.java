
package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.event.AiCommentaryCreatedEvent;
import com.krikbuzz.krikbuzz_live.ai.commentary.repository.AiCommentaryRepository;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventStatus;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AiCommentaryPersistenceService {

    private final AiCommentaryRepository repository;
    private final EventOutboxRepository outboxRepository;
    private final EventOutboxService outboxService;
    private final ApplicationEventPublisher eventPublisher;
    private final String provider;
    private final String deployment;

    public AiCommentaryPersistenceService(
            AiCommentaryRepository repository,
            EventOutboxRepository outboxRepository,
            EventOutboxService outboxService,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.ai.commentary.mode:ai}") String mode,
            @Value("${app.ai.commentary.azure.deployment:}") String aiDeployment
    ) {
        this.repository = repository;
        this.outboxRepository = outboxRepository;
        this.outboxService = outboxService;
        this.eventPublisher = eventPublisher;
        boolean templateMode = "template".equalsIgnoreCase(mode);
        this.provider = templateMode ? "built-in-template" : "azure-ai-foundry";
        this.deployment = templateMode
                ? "cricket-commentary-templates-v1"
                : aiDeployment;
    }

    @Transactional
    public AiCommentaryResponse persist(
            UUID matchId,
            UUID ballId,
            String commentaryText
    ) {

        validateCommentary(commentaryText);

        int inserted = repository.insertIfAbsent(
                matchId,
                ballId,
                commentaryText.trim(),
                provider,
                deployment
        );

        var commentary = repository.findByBall_Id(ballId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Ball does not exist for match " + matchId
                ));

        if (!commentary.getMatch().getId().equals(matchId)) {
            throw new IllegalArgumentException(
                    "Ball does not belong to the supplied match"
            );
        }

        AiCommentaryResponse response =
                AiCommentaryResponse.from(commentary);

        if (inserted == 1) {
            eventPublisher.publishEvent(
                    new AiCommentaryCreatedEvent(response)
            );
        }

        return response;
    }

    @Transactional
    public CompletionResult complete(
            UUID requestEventId,
            UUID workerId,
            UUID matchId,
            UUID ballId,
            long sequenceNumber,
            String commentaryText,
            String provider,
            String deployment
    ) {

        validateCommentary(commentaryText);

        EventOutbox request = outboxRepository
                .findByIdForUpdate(requestEventId)
                .orElseThrow(() -> new IllegalStateException(
                        "Commentary request not found: " + requestEventId
                ));

        boolean ownsRequest =
                request.getStatus() == OutboxEventStatus.PROCESSING
                && workerId.toString().equals(request.getLockedBy());

        if (!ownsRequest) {
            return new CompletionResult(false, null);
        }

        if (request.getEventType() != OutboxEventType.COMMENTARY_REQUESTED
                || request.getAggregateType() != OutboxAggregateType.BALL
                || !request.getAggregateId().equals(ballId)
                || !request.getMatchId().equals(matchId)
                || request.getSequenceNumber() != sequenceNumber) {

            throw new IllegalStateException(
                    "Commentary request does not match the supplied ball"
            );
        }

        repository.insertIfAbsent(
                matchId,
                ballId,
                commentaryText.trim(),
                provider,
                deployment
        );

        var commentary = repository.findByBall_Id(ballId)
                .orElseThrow(() -> new IllegalStateException(
                        "Commentary persistence failed for ball " + ballId
                ));

        if (!commentary.getMatch().getId().equals(matchId)) {
            throw new IllegalArgumentException(
                    "Ball does not belong to the supplied match"
            );
        }

        AiCommentaryResponse response =
                AiCommentaryResponse.from(commentary);

        // Create the durable delivery event in this transaction.
        // This also repairs requests whose commentary was inserted
        // by the previous Phase 3.2 implementation.
        outboxService.createCommentaryCreatedEvent(
                commentary.getId(),
                matchId,
                sequenceNumber
        );

        // Complete the request in the same transaction.
        request.markPublished();

        

        return new CompletionResult(true, response);
    }

    private void validateCommentary(String commentaryText) {

        if (commentaryText == null || commentaryText.isBlank()) {
            throw new IllegalArgumentException(
                    "Commentary cannot be blank"
            );
        }

        if (commentaryText.length() > 2000) {
            throw new IllegalArgumentException(
                    "Commentary cannot exceed 2000 characters"
            );
        }
    }

    public record CompletionResult(
            boolean completed,
            AiCommentaryResponse commentary
    ) {
    }
}
