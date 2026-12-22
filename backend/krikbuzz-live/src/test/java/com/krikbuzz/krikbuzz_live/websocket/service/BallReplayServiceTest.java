package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.mockito.Mockito.*;

class BallReplayServiceTest {

    @Test
    void shouldRequestOnlyBallsAfterGivenSequence() {

        BallRepository repository = mock(BallRepository.class);

        BallReplayService service = new BallReplayService(repository);

        UUID matchId = UUID.randomUUID();

        service.getBallsAfter(matchId, 25);

        verify(repository).findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                matchId,
                25
        );
    }
}