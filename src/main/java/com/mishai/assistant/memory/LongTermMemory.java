package com.mishai.assistant.memory;

import java.util.List;

public interface LongTermMemory {
    void remember(String text);
    List<String> recall(String query);

    static LongTermMemory disabled() {
        return new LongTermMemory() {
            public void remember(String text) {}
            public List<String> recall(String query) { return List.of(); }
        };
    }
}
