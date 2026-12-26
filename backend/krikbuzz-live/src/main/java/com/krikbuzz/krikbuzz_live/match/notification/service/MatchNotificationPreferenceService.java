package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.entity.Match;
import com.krikbuzz.krikbuzz_live.match.notification.api.dto.MatchNotificationPreferenceRequest;
import com.krikbuzz.krikbuzz_live.match.notification.api.dto.MatchNotificationPreferenceResponse;
import com.krikbuzz.krikbuzz_live.match.notification.entity.MatchNotificationPreference;
import com.krikbuzz.krikbuzz_live.match.notification.repository.MatchNotificationPreferenceRepository;
import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class MatchNotificationPreferenceService {

    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final MatchNotificationPreferenceRepository preferenceRepository;

    public MatchNotificationPreferenceService(
            UserRepository userRepository,
            MatchRepository matchRepository,
            MatchNotificationPreferenceRepository preferenceRepository
    ) {
        this.userRepository = userRepository;
        this.matchRepository = matchRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Transactional
    public MatchNotificationPreferenceResponse update(
            String email,
            UUID matchId,
            MatchNotificationPreferenceRequest request
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        MatchNotificationPreference preference =
                preferenceRepository
                        .findByUser_IdAndMatch_Id(user.getId(), matchId)
                        .orElseGet(() ->
                                new MatchNotificationPreference(user, match)
                        );

        preference.setWicketsEnabled(request.wicketsEnabled());

        MatchNotificationPreference saved =
                preferenceRepository.save(preference);

        return new MatchNotificationPreferenceResponse(
                matchId,
                saved.isWicketsEnabled()
        );
    }
}