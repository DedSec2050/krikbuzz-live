package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.event.AiCommentaryCreatedEvent;
import com.krikbuzz.krikbuzz_live.ai.commentary.repository.AiCommentaryRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AiCommentaryPersistenceService {

    private static final String PROVIDER = "azure-ai-foundry";

    private final AiCommentaryRepository repository;
    private final ApplicationEventPublisher eventPublisher;
    private final String deployment;

    public AiCommentaryPersistenceService(
            AiCommentaryRepository repository,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.ai.commentary.azure.deployment}")
            String deployment
    ) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.deployment = deployment;
    }

    @Transactional
    public AiCommentaryResponse persist(
            UUID matchId,
            UUID ballId,
            String commentaryText
    ) {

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

        int inserted = repository.insertIfAbsent(
                matchId,
                ballId,
                commentaryText.trim(),
                PROVIDER,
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
}