package com.krikbuzz.krikbuzz_live.identity.service;

import com.krikbuzz.krikbuzz_live.identity.api.dto.AuthResponse;

public record IssuedAuthSession(
        AuthResponse response,
        String refreshToken
) {
}
