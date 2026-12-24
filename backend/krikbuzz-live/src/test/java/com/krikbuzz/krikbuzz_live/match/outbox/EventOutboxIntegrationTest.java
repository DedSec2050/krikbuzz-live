
package com.krikbuzz.krikbuzz_live.match.outbox;

import com.krikbuzz.krikbuzz_live.KrikbuzzLiveApplication;
import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.DeliveryType;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxAggregateType;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventStatus;
import com.krikbuzz.krikbuzz_live.match.outbox.entity.OutboxEventType;
import com.krikbuzz.krikbuzz_live.match.outbox.repository.EventOutboxRepository;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import com.krikbuzz.krikbuzz_live.match.repository.InningsRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;
import com.krikbuzz.krikbuzz_live.match.service.MatchEngineService;
import com.krikbuzz.krikbuzz_live.match.service.RecordDeliveryCommand;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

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
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate =
                new TransactionTemplate(transactionManager);
    }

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

    private Match createMatch() {

        Match match = new Match(
                "India",
                "Australia",
                "Test Stadium"
        );

        return matchRepository.saveAndFlush(match);
    }

    private Innings createInnings(Match match) {

        Innings innings = new Innings(
                match,
                1,
                "India",
                "Australia"
        );

        return inningsRepository.saveAndFlush(innings);
    }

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
}
