
package com.krikbuzz.krikbuzz_live.identity.api.dto;

import java.util.UUID;

import com.krikbuzz.krikbuzz_live.identity.entity.User;

public record UserResponse(
        UUID id,
        String name,
        String email,
        String role
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name()
        );
    }
}
