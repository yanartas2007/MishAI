package com.mishai.assistant.llm;

import com.mishai.assistant.tools.ToolCall;
import java.util.List;

public record ChatResponse(String content, List<ToolCall> toolCalls, Usage usage) {
    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }
}