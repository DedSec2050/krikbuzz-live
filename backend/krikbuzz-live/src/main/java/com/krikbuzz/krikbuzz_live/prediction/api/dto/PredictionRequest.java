package com.krikbuzz.krikbuzz_live.prediction.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PredictionRequest(

        @NotNull
        @Min(1)
        @Max(2)
        Integer innings,

        @NotNull
        @Min(1)
        Integer over,

        @NotBlank
        String bucket

) {
}