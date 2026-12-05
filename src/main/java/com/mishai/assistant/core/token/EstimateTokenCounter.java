package com.mishai.assistant.core.token;

import com.mishai.assistant.llm.ChatMessage;
import java.util.List;

public class EstimateTokenCounter implements TokenCounter {
    @Override
    public int count(List<ChatMessage> messages) {
        return 3 + messages.stream().mapToInt(m -> 4 + (m.toString().length() + 3) / 4).sum();
    }
}
