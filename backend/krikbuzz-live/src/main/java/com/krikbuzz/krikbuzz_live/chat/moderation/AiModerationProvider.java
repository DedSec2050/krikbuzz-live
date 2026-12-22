
package com.krikbuzz.krikbuzz_live.chat.moderation;

public interface AiModerationProvider {

    ModerationResult moderate(String text);
}
