package com.mishai.assistant.core;

import com.mishai.assistant.llm.ChatMessage;
import com.mishai.assistant.tools.ToolCall;
import com.mishai.assistant.tools.ToolResult;

import java.util.List;

public interface ContextManager {
    List<ChatMessage> messages();

    void appendUserMessage(String content);
    void appendAssistantMessage(String content);
    void appendAssistantToolCalls(String content, List<ToolCall> toolCalls);
    void appendToolResult(String callId, String toolName, ToolResult result);

    void maybeCompact();
}