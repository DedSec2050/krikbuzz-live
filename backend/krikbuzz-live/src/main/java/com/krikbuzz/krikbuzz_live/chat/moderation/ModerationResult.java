
package com.krikbuzz.krikbuzz_live.chat.moderation;

import java.util.List;

public record ModerationResult(
        boolean approved,
        List<String> flaggedCategories
) {
    public ModerationResult {
        flaggedCategories = List.copyOf(flaggedCategories);
    }
}
