package com.krikbuzz.krikbuzz_live.match.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.outbox.service.EventOutboxService;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.prediction.service.PredictionScoringService;
import com.krikbuzz.krikbuzz_live.websocket.event.BallRecordedEvent;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class MatchEngineService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScoreCalculator scoreCalculator;
    private final EventOutboxService eventOutboxService;
	private final ApplicationEventPublisher eventPublisher;
	private final PredictionScoringService predictionScoringService;

    public MatchEngineService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScoreCalculator scoreCalculator,
			ApplicationEventPublisher eventPublisher,
			PredictionScoringService predictionScoringService,
			EventOutboxService eventOutboxService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scoreCalculator = scoreCalculator;
		this.eventPublisher = eventPublisher;
		this.predictionScoringService = predictionScoringService;
		this.eventOutboxService = eventOutboxService;
    }

    @Transactional
    public Ball recordDelivery(RecordDeliveryCommand command) {

        Match match = matchRepository
                .findByIdForUpdate(command.matchId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Match not found"
                ));

        Innings innings = inningsRepository
                .findById(command.inningsId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Innings not found"
                ));

        if (!innings.getMatch().getId().equals(match.getId())) {
            throw new IllegalArgumentException(
                    "Innings does not belong to this match"
            );
        }

        if (innings.getStatus() ==
                com.krikbuzz.krikbuzz_live.match.entity.InningsStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Cannot record a delivery in a completed innings"
            );
        }

        match.startInnings(innings.getInningsNumber());

        long sequenceNumber = match.nextBallSequence();

        int overNumber = (innings.getLegalBalls() / 6) + 1;

        Ball ball = new Ball(
                match,
                innings,
                sequenceNumber,
                overNumber,
                command.striker(),
                command.nonStriker(),
                command.bowler(),
                command.runsOffBat(),
                command.extras(),
                command.deliveryType(),
                command.wicketType(),
                command.dismissedBatter()
        );

        Ball savedBall = ballRepository.save(ball);

		innings.recordDelivery(savedBall);

		if (savedBall.isLegalDelivery()
				&& innings.getLegalBalls() % 6 == 0) {

			predictionScoringService.scoreCompletedOver(
					savedBall.getMatch().getId(),
					innings.getId(),
					savedBall.getOverNumber()
			);
		}

		// Durable event: same PostgreSQL transaction.
		eventOutboxService.createBallRecordedEvent(savedBall);

		// Durable event: same PostgreSQL transaction.
		eventOutboxService.createCommentaryRequestedEvent(savedBall);
		
		// Durable event: same PostgreSQL transaction.
		eventOutboxService.createWicketRecordedEvent(savedBall);

		// Keep the existing event flow for now.
		eventPublisher.publishEvent(
				new BallRecordedEvent(BallResponse.from(savedBall))
		);

		return savedBall;
    }

    @Transactional(readOnly = true)
    public ScoreSnapshot getScore(UUID inningsId) {

        Innings innings = inningsRepository
                .findById(inningsId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Innings not found"
                ));

        return scoreCalculator.calculate(innings);
    }

    @Transactional
	public void completeMatch(UUID matchId, UUID inningsId) {

		Match match = matchRepository
				.findByIdForUpdate(matchId)
				.orElseThrow(() -> new IllegalArgumentException(
						"Match not found"
				));

		Innings innings = inningsRepository
				.findById(inningsId)
				.orElseThrow(() -> new IllegalArgumentException(
						"Innings not found"
				));

		if (!innings.getMatch().getId().equals(match.getId())) {
			throw new IllegalArgumentException(
					"Innings does not belong to this match"
			);
		}

		innings.complete();
		match.complete();
	}
}