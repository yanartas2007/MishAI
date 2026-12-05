package com.mishai.assistant.memory;

/** Session-specific context, separate from persisted vector memory. */
public interface ShortTermMemory {
    void reset(String recalled);
    String sessionTranscript();
}
