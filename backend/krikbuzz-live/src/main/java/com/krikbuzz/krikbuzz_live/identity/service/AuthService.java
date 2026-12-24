
package com.krikbuzz.krikbuzz_live.identity.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import com.krikbuzz.krikbuzz_live.identity.api.dto.AuthResponse;
import com.krikbuzz.krikbuzz_live.identity.api.dto.LoginRequest;
import com.krikbuzz.krikbuzz_live.identity.api.dto.SignupRequest;
import com.krikbuzz.krikbuzz_live.identity.api.dto.UserResponse;
import com.krikbuzz.krikbuzz_live.identity.entity.RefreshToken;
import com.krikbuzz.krikbuzz_live.identity.entity.Role;
import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.RefreshTokenRepository;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.identity.security.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final long refreshTokenExpirationMs;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.auth.refresh-token.expiration-ms:2592000000}"
            ) long refreshTokenExpirationMs
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
    }

    @Transactional
    public IssuedAuthSession signup(SignupRequest request) {

        String email = normalizeEmail(request.email());

        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        User user = new User(
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                Role.FAN
        );

        user = userRepository.saveAndFlush(user);

        return createSession(user);
    }

    @Transactional
    public IssuedAuthSession login(LoginRequest request) {

        String email = normalizeEmail(request.email());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> invalidCredentials());

        if (!passwordEncoder.matches(
                request.password(),
                user.getPasswordHash()
        )) {
            throw invalidCredentials();
        }

        return createSession(user);
    }

    @Transactional
    public IssuedAuthSession refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidRefreshToken();
        }

        RefreshToken current = refreshTokenRepository
                .findByTokenHashForUpdate(hashToken(rawToken))
                .orElseThrow(this::invalidRefreshToken);

        Instant now = Instant.now();
        if (!current.isUsableAt(now)) {
            throw invalidRefreshToken();
        }

        User user = current.getUser();
        current.revoke(now);
        return createSession(user);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        refreshTokenRepository.findByTokenHash(hashToken(rawToken))
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    private IssuedAuthSession createSession(User user) {
        byte[] randomToken = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(randomToken);
        String rawRefreshToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomToken);

        refreshTokenRepository.save(new RefreshToken(
                user,
                hashToken(rawRefreshToken),
                Instant.now().plusMillis(refreshTokenExpirationMs)
        ));

        return new IssuedAuthSession(
                new AuthResponse(
                        jwtService.generateToken(user),
                        UserResponse.from(user)
                ),
                rawRefreshToken
        );
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        );
    }

    private ResponseStatusException invalidRefreshToken() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Refresh token is invalid or expired"
        );
    }
}
