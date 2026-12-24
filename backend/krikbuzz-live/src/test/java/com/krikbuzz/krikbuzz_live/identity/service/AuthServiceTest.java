package com.krikbuzz.krikbuzz_live.identity.service;

import com.krikbuzz.krikbuzz_live.identity.api.dto.LoginRequest;
import com.krikbuzz.krikbuzz_live.identity.entity.RefreshToken;
import com.krikbuzz.krikbuzz_live.identity.entity.Role;
import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.RefreshTokenRepository;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;
import com.krikbuzz.krikbuzz_live.identity.security.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    @Test
    void refreshRotatesTokenAndRevokesThePreviousOne() {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository =
                mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtService jwtService = mock(JwtService.class);
        User user = new User(
                "Fan",
                "fan@example.com",
                "password-hash",
                Role.FAN
        );

        when(userRepository.findByEmail("fan@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "password-hash"))
                .thenReturn(true);
        when(jwtService.generateToken(user))
                .thenReturn("access-token-one", "access-token-two");

        AuthService authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                86_400_000
        );

        IssuedAuthSession firstSession = authService.login(
                new LoginRequest("fan@example.com", "password")
        );
        var savedToken = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(savedToken.capture());
        RefreshToken persistedRefreshToken = savedToken.getValue();

        when(refreshTokenRepository.findByTokenHashForUpdate(anyString()))
                .thenReturn(Optional.of(persistedRefreshToken));

        IssuedAuthSession renewedSession = authService.refresh(
                firstSession.refreshToken()
        );

        assertNotNull(firstSession.refreshToken());
        assertNotEquals(firstSession.refreshToken(), renewedSession.refreshToken());
        assertEquals("access-token-two", renewedSession.response().token());
        assertNotNull(persistedRefreshToken.getRevokedAt());
        verify(refreshTokenRepository, org.mockito.Mockito.times(2))
                .save(any(RefreshToken.class));
    }
}
