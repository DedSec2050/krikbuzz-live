
package com.krikbuzz.krikbuzz_live.identity.api.dto;

public record AuthResponse(
        String token,
        UserResponse user
) {}
