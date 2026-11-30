package com.mishai.assistant.llm;

import com.mishai.assistant.tools.ToolCall;
import java.util.List;

public sealed interface ChatMessage {
    String role();

    record System(String content) implements ChatMessage {
        public String role() { return "system"; }
    }
    record User(String content) implements ChatMessage {
        public String role() { return "user"; }
    }
    record Assistant(String content, List<ToolCall> toolCalls) implements ChatMessage {
        public String role() { return "assistant"; }
        public Assistant(String content) { this(content, List.of()); }
    }
    record Tool(String toolCallId, String toolName, String content) implements ChatMessage {
        public String role() { return "tool"; }
    }
}