package com.mishai.assistant.core.token;

import com.mishai.assistant.llm.ChatMessage;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TokenCounterTest {
    @Test void bothCountersGrowWithText() {
        for (TokenCounter counter : List.of(new EstimateTokenCounter(), new JtokkitTokenCounter("O200K_BASE"))) {
            int shortCount = counter.count(List.of(new ChatMessage.User("Привет")));
            int longCount = counter.count(List.of(new ChatMessage.User("Привет мир! ".repeat(100))));
            assertTrue(shortCount > 0);
            assertTrue(longCount > shortCount);
        }
    }
}
