package com.krikbuzz.krikbuzz_live.ai.ask.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskMatchRequest(

        @NotBlank(message = "Question cannot be blank")
        @Size(max = 500, message = "Question cannot exceed 500 characters")
        String question

) {
}