
package com.krikbuzz.krikbuzz_live.identity.api;

import com.krikbuzz.krikbuzz_live.identity.api.dto.AuthResponse;
import com.krikbuzz.krikbuzz_live.identity.api.dto.LoginRequest;
import com.krikbuzz.krikbuzz_live.identity.api.dto.SignupRequest;
import com.krikbuzz.krikbuzz_live.identity.service.IssuedAuthSession;
import com.krikbuzz.krikbuzz_live.identity.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "krikbuzz_refresh";

    private final AuthService authService;
    private final Duration refreshTokenLifetime;
    private final boolean refreshCookieSecure;

    public AuthController(
            AuthService authService,
            @Value("${app.auth.refresh-token.expiration-ms:2592000000}")
            long refreshTokenExpirationMs,
            @Value("${app.auth.refresh-cookie.secure:false}")
            boolean refreshCookieSecure
    ) {
        this.authService = authService;
        this.refreshTokenLifetime = Duration.ofMillis(refreshTokenExpirationMs);
        this.refreshCookieSecure = refreshCookieSecure;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(
            @Valid @RequestBody SignupRequest request
    ) {
        return created(authService.signup(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {
        return ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false)
            String refreshToken
    ) {
        return ok(authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false)
            String refreshToken
    ) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<AuthResponse> created(IssuedAuthSession session) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(
                        session.refreshToken(),
                        refreshTokenLifetime
                ).toString())
                .body(session.response());
    }

    private ResponseEntity<AuthResponse> ok(IssuedAuthSession session) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(
                        session.refreshToken(),
                        refreshTokenLifetime
                ).toString())
                .body(session.response());
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }
}
