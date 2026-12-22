package com.krikbuzz.krikbuzz_live.prediction.entity;

public enum PredictionBucket {

    ZERO_TO_FIVE("0-5"),
    SIX_TO_TEN("6-10"),
    ELEVEN_PLUS("11+");

    private final String value;

    PredictionBucket(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static PredictionBucket fromValue(String value) {
        for (PredictionBucket bucket : values()) {
            if (bucket.value.equals(value)) {
                return bucket;
            }
        }

        throw new IllegalArgumentException(
                "Invalid prediction bucket: " + value
        );
    }
}