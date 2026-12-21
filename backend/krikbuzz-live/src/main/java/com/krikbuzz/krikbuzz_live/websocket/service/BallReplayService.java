package com.krikbuzz.krikbuzz_live.websocket.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;
import com.krikbuzz.krikbuzz_live.match.repository.BallRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BallReplayService {

    private final BallRepository ballRepository;

    public BallReplayService(BallRepository ballRepository) {
        this.ballRepository = ballRepository;
    }

    @Transactional(readOnly = true)
    public List<BallResponse> getBallsAfter(
            UUID matchId,
            long since
    ) {
        return ballRepository
                .findByMatch_IdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        matchId,
                        since
                )
                .stream()
                .map(BallResponse::from)
                .toList();
    }
}