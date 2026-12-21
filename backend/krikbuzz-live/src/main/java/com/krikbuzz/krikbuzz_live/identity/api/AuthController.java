
package com.krikbuzz.krikbuzz_live.identity.api;

import com.krikbuzz.krikbuzz_live.identity.api.dto.AuthResponse;
import com.krikbuzz.krikbuzz_live.identity.api.dto.LoginRequest;
import com.krikbuzz.krikbuzz_live.identity.api.dto.SignupRequest;
import com.krikbuzz.krikbuzz_live.identity.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse signup(
            @Valid @RequestBody SignupRequest request
    ) {
        return authService.signup(request);
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request
    ) {
        return authService.login(request);
    }
}
