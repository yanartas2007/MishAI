package com.mishai.assistant.llm;

import com.mishai.assistant.tools.ToolDefinition;
import java.util.List;

public record ChatRequest(List<ChatMessage> messages, List<ToolDefinition> tools, String model) {
    public ChatRequest(List<ChatMessage> messages, List<ToolDefinition> tools) {
        this(messages, tools, null);
    }
}
