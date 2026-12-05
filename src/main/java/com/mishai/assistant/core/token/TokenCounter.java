package com.mishai.assistant.core.token;

import com.mishai.assistant.llm.ChatMessage;
import java.util.List;

@FunctionalInterface
public interface TokenCounter {
    int count(List<ChatMessage> messages);
}
