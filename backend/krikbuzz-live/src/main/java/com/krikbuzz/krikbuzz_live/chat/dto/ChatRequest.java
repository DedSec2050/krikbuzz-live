
package com.krikbuzz.krikbuzz_live.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(

        @NotBlank(message = "Message cannot be blank")
        @Size(
                max = 2000,
                message = "Message cannot exceed 2000 characters"
        )
        String text

) {
}
