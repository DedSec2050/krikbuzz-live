
package com.krikbuzz.krikbuzz_live.prediction.repository;

import java.util.UUID;

public interface LeaderboardProjection {

    UUID getUserId();

    String getUserName();

    Long getTotalPoints();

    Long getPredictionsScored();
}
