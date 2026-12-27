
package com.krikbuzz.krikbuzz_live.match.outbox;

import com.krikbuzz.krikbuzz_live.KrikbuzzLiveApplication;
import com.krikbuzz.krikbuzz_live.ai.commentary.repository.AiCommentaryRepository;
import com.krikbuzz.krikbuzz_live.ai.commentary.service.AiCommentaryPersistenceService;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.entity.WicketType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.EventOutbox;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventStatus;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for delivery and AI commentary transactional outbox behavior.
 *
 * <p>These tests use PostgreSQL and Redis containers to verify that persisted domain changes and
 * their outbox events are committed or rolled back together.
 */
@SpringBootTest(
        classes = KrikbuzzLiveApplication.class,
        properties = {
                "app.simulator.enabled=false",
                "app.bootstrap-admin.email=outbox-test-admin@krikbuzz.local",
                "app.bootstrap-admin.password=OutboxTestAdminPassword123!",
                "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "app.moderation.azure.enabled=false",
                "app.ai.commentary.enabled=false"
        }
)
@Testcontainers(disabledWithoutDocker = true)
class EventOutboxIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18-alpine")
                    .withDatabaseName("krikbuzz_test")
                    .withUsername("test")
                    .withPassword("test");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(
                    DockerImageName.parse("redis:7-alpine")
            ).withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                POSTGRES::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                POSTGRES::getUsername
        );

        registry.add(
                "spring.datasource.password",
                POSTGRES::getPassword
        );

        registry.add(
                "spring.data.redis.host",
                REDIS::getHost
        );

        registry.add(
                "spring.data.redis.port",
                () -> REDIS.getMappedPort(6379)
        );

        registry.add(
                "spring.data.redis.password",
                () -> ""
        );
    }

    @Autowired
    private MatchEngineService matchEngineService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private InningsRepository inningsRepository;

    @Autowired
    private BallRepository ballRepository;

    @Autowired
    private EventOutboxRepository eventOutboxRepository;

    @Autowired
    private AiCommentaryRepository aiCommentaryRepository;

    @Autowired
    private AiCommentaryPersistenceService commentaryPersistenceService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

    /**
     * Verifies that an AI commentary and its {@code COMMENTARY_CREATED} event are committed atomically.
     */
    @Test
    void shouldPersistCommentaryAndCreatedEventAtomically() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        Ball ball = matchEngineService.recordDelivery(
                createCommand(match.getId(), innings.getId())
        );

        UUID workerId = UUID.randomUUID();
        EventOutbox request = createCommentaryRequest(ball, workerId);

        var result = commentaryPersistenceService.complete(
                request.getId(),
                workerId,
                match.getId(),
                ball.getId(),
                ball.getSequenceNumber(),
                "A superb boundary through the covers.",
                "test-provider",
                "test-deployment"
        );

        assertTrue(result.completed());
        assertNotNull(result.commentary());
        assertEquals("test-provider", result.commentary().provider());
        assertEquals("test-deployment", result.commentary().deployment());
        assertTrue(aiCommentaryRepository.findByBall_Id(ball.getId()).isPresent());

        EventOutbox updatedRequest =
                eventOutboxRepository.findById(request.getId()).orElseThrow();

        assertEquals(OutboxEventStatus.PUBLISHED, updatedRequest.getStatus());

        var createdEvents =
                eventOutboxRepository.findByMatchIdOrderByCreatedAtAsc(match.getId())
                        .stream()
                        .filter(event ->
                                event.getEventType() == OutboxEventType.COMMENTARY_CREATED
                        )
                        .toList();

        assertEquals(1, createdEvents.size());
        assertEquals(
                OutboxAggregateType.AI_COMMENTARY,
                createdEvents.getFirst().getAggregateType()
        );
        assertEquals(
                result.commentary().id(),
                createdEvents.getFirst().getAggregateId()
        );
    }

    /**
     * Verifies that a forced transaction failure rolls back commentary and its created event.
     */
    @Test
    void shouldRollbackCommentaryAndCreatedEventWhenTransactionFails() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        Ball ball = matchEngineService.recordDelivery(
                createCommand(match.getId(), innings.getId())
        );

        UUID workerId = UUID.randomUUID();
        EventOutbox request = createCommentaryRequest(ball, workerId);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status -> {
                    commentaryPersistenceService.complete(
                            request.getId(),
                            workerId,
                            match.getId(),
                            ball.getId(),
                            ball.getSequenceNumber(),
                            "A superb boundary through the covers.",
                            "test-provider",
                            "test-deployment"
                    );

                    throw new IllegalStateException("Force rollback");
                })
        );

        assertTrue(aiCommentaryRepository.findByBall_Id(ball.getId()).isEmpty());
        assertEquals(
                OutboxEventStatus.PROCESSING,
                eventOutboxRepository.findById(request.getId())
                        .orElseThrow()
                        .getStatus()
        );

        long createdEventCount =
                eventOutboxRepository
                        .findByMatchIdOrderByCreatedAtAsc(match.getId())
                        .stream()
                        .filter(event ->
                                event.getEventType() == OutboxEventType.COMMENTARY_CREATED
                        )
                        .count();

        assertEquals(0, createdEventCount);
    }

    /**
     * Verifies that completing an existing commentary still creates one {@code COMMENTARY_CREATED}
     * event.
     */
    @Test
    void shouldCreateDeliveryEventWhenCommentaryAlreadyExists() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        Ball ball = matchEngineService.recordDelivery(
                createCommand(match.getId(), innings.getId())
        );

        commentaryPersistenceService.persist(
                match.getId(),
                ball.getId(),
                "Previously persisted commentary."
        );

        UUID workerId = UUID.randomUUID();
        EventOutbox request = createCommentaryRequest(ball, workerId);

        var result = commentaryPersistenceService.complete(
                request.getId(),
                workerId,
                match.getId(),
                ball.getId(),
                ball.getSequenceNumber(),
                "Regenerated commentary.",
                "test-provider",
                "test-deployment"
        );

        assertTrue(result.completed());
        assertEquals(
                1,
                aiCommentaryRepository.findByBall_Id(ball.getId()).stream().count()
        );
        assertEquals(
                OutboxEventStatus.PUBLISHED,
                eventOutboxRepository.findById(request.getId())
                        .orElseThrow()
                        .getStatus()
        );

        long createdEventCount =
                eventOutboxRepository
                        .findByMatchIdOrderByCreatedAtAsc(match.getId())
                        .stream()
                        .filter(event ->
                                event.getEventType() == OutboxEventType.COMMENTARY_CREATED
                        )
                        .count();

        assertEquals(1, createdEventCount);
    }

    /**
     * Verifies that a worker cannot complete a request owned by a different worker.
     */
    @Test
    void shouldRejectCompletionFromWorkerThatDoesNotOwnRequest() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        Ball ball = matchEngineService.recordDelivery(
                createCommand(match.getId(), innings.getId())
        );

        UUID actualWorker = UUID.randomUUID();
        UUID staleWorker = UUID.randomUUID();
        EventOutbox request = createCommentaryRequest(ball, actualWorker);

        var result = commentaryPersistenceService.complete(
                request.getId(),
                staleWorker,
                match.getId(),
                ball.getId(),
                ball.getSequenceNumber(),
                "This commentary must not be persisted.",
                "test-provider",
                "test-deployment"
        );

        assertFalse(result.completed());
        assertTrue(aiCommentaryRepository.findByBall_Id(ball.getId()).isEmpty());
    }

    /**
     * Verifies that recording a ball and creating its outbox event are committed together.
     */
    @Test
    void shouldPersistBallAndOutboxEventTogether() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        Ball ball = matchEngineService.recordDelivery(
                createCommand(match.getId(), innings.getId())
        );

        assertNotNull(ball.getId());

        var events =
                eventOutboxRepository.findByMatchIdOrderByCreatedAtAsc(
                        match.getId()
                );

        assertEquals(1, events.size());

        var event = events.getFirst();

        assertEquals(
                OutboxEventType.BALL_RECORDED,
                event.getEventType()
        );

        assertEquals(
                OutboxAggregateType.BALL,
                event.getAggregateType()
        );

        assertEquals(ball.getId(), event.getAggregateId());
        assertEquals(match.getId(), event.getMatchId());
        assertEquals(ball.getSequenceNumber(), event.getSequenceNumber());

        assertEquals(
                OutboxEventStatus.PENDING,
                event.getStatus()
        );

        assertEquals(
                1,
                ballRepository
                        .findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                                match.getId(),
                                0
                        )
                        .size()
        );
    }

    @Test
    void shouldPersistTheDismissedBatterWithAWicketDelivery() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        matchEngineService.recordDelivery(
                new RecordDeliveryCommand(
                        match.getId(),
                        innings.getId(),
                        "Batter One",
                        "Batter Two",
                        "Bowler One",
                        0,
                        0,
                        DeliveryType.NORMAL,
                        WicketType.RUN_OUT,
                        "Batter Two"
                )
        );

        Ball persistedBall =
                ballRepository.findByInnings_IdOrderBySequenceNumberAsc(
                        innings.getId()
                ).getFirst();

        assertEquals("Batter Two", persistedBall.getDismissedBatter());
        assertEquals(WicketType.RUN_OUT, persistedBall.getWicketType());
    }

    /**
     * Verifies that a forced transaction failure rolls back both the ball and its outbox event.
     */
    @Test
    void shouldRollbackBallAndOutboxEventTogether() {
        Match match = createMatch();
        Innings innings = createInnings(match);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status -> {
                    matchEngineService.recordDelivery(
                            createCommand(match.getId(), innings.getId())
                    );

                    throw new IllegalStateException("Force rollback");
                })
        );

        assertTrue(
                ballRepository
                        .findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                                match.getId(),
                                0
                        )
                        .isEmpty()
        );

        assertEquals(
                0,
                eventOutboxRepository.countByMatchId(match.getId())
        );

        Match persistedMatch =
                matchRepository.findById(match.getId()).orElseThrow();

        assertEquals(0, persistedMatch.getLastBallSeq());
    }

    /**
     * Creates and persists a match for an integration test scenario.
     *
     * @return the persisted match
     */
    private Match createMatch() {
        Match match = new Match(
                "India",
                "Australia",
                "Test Stadium"
        );

        return matchRepository.saveAndFlush(match);
    }

    /**
     * Creates and persists an innings associated with the supplied match.
     *
     * @param match the match that owns the innings
     * @return the persisted innings
     */
    private Innings createInnings(Match match) {
        Innings innings = new Innings(
                match,
                1,
                "India",
                "Australia"
        );

        return inningsRepository.saveAndFlush(innings);
    }

    /**
     * Builds a normal delivery command for the match and innings supplied by a test.
     *
     * @param matchId match identifier
     * @param inningsId innings identifier
     * @return a command that records the test delivery
     */
    private RecordDeliveryCommand createCommand(
            UUID matchId,
            UUID inningsId
    ) {
        return new RecordDeliveryCommand(
                matchId,
                inningsId,
                "Batter One",
                "Batter Two",
                "Bowler One",
                4,
                0,
                DeliveryType.NORMAL,
                null
        );
    }

    /**
     * Creates a commentary request outbox event and assigns it to a worker.
     *
     * @param ball the ball for which commentary was requested
     * @param workerId identifier of the worker that owns the processing lease
     * @return the persisted outbox event
     */
    private EventOutbox createCommentaryRequest(Ball ball, UUID workerId) {
        EventOutbox event = new EventOutbox(
                OutboxEventType.COMMENTARY_REQUESTED,
                OutboxAggregateType.BALL,
                ball.getId(),
                ball.getMatch().getId(),
                ball.getSequenceNumber()
        );

        event.markProcessing(
                workerId.toString(),
                Instant.now().plusSeconds(120)
        );

        return eventOutboxRepository.saveAndFlush(event);
    }
}
