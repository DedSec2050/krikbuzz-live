package com.krikbuzz.krikbuzz_live.match.notification.service;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.match.notification.api.dto.PushSubscriptionRequest;
import com.krikbuzz.krikbuzz_live.match.notification.entity.PushSubscription;
import com.krikbuzz.krikbuzz_live.match.notification.repository.PushSubscriptionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Service
public class PushSubscriptionService {

    private final UserRepository userRepository;
    private final PushSubscriptionRepository subscriptionRepository;

    public PushSubscriptionService(
            UserRepository userRepository,
            PushSubscriptionRepository subscriptionRepository
    ) {
        this.userRepository = userRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional
    public void register(
            String email,
            PushSubscriptionRequest request
    ) {
        User user = findUser(email);

        validateEndpoint(request.endpoint());

        PushSubscription subscription = subscriptionRepository
                .findByEndpoint(request.endpoint())
                .orElse(null);

        if (subscription != null) {
            if (!subscription.getUser().getId().equals(user.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This push endpoint is already registered"
                );
            }

            subscription.updateKeys(
                    request.keys().p256dh(),
                    request.keys().auth()
            );

            return;
        }

        subscriptionRepository.save(
                new PushSubscription(
                        user,
                        request.endpoint(),
                        request.keys().p256dh(),
                        request.keys().auth()
                )
        );
    }

    @Transactional
    public void delete(String email, String endpoint) {
        User user = findUser(email);

        subscriptionRepository.deleteByEndpointAndUser_Id(
                endpoint,
                user.getId()
        );
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }

    private void validateEndpoint(String endpoint) {
        try {
            URI uri = URI.create(endpoint);

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getUserInfo() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid push subscription endpoint"
            );
        }
    }
}