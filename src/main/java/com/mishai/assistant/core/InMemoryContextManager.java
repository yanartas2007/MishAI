package com.mishai.assistant.core;

import com.mishai.assistant.llm.ChatMessage;
import com.mishai.assistant.tools.ToolCall;
import com.mishai.assistant.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class InMemoryContextManager implements ContextManager {

    private static final Logger log = LoggerFactory.getLogger(InMemoryContextManager.class);

    private final List<ChatMessage> messages = new ArrayList<>();
    private final int maxMessages;

    public InMemoryContextManager(int maxMessages) {
        this.maxMessages = maxMessages;
    }

    @Override
    public synchronized List<ChatMessage> messages() {
        return List.copyOf(messages);
    }

    @Override
    public synchronized void appendUserMessage(String content) {
        messages.add(new ChatMessage.User(content));
    }

    @Override
    public synchronized void appendAssistantMessage(String content) {
        messages.add(new ChatMessage.Assistant(content == null ? "" : content));
    }

    @Override
    public synchronized void appendAssistantToolCalls(String content, List<ToolCall> toolCalls) {
        messages.add(new ChatMessage.Assistant(content == null ? "" : content, List.copyOf(toolCalls)));
    }

    @Override
    public synchronized void appendToolResult(String callId, String toolName, ToolResult result) {
        messages.add(new ChatMessage.Tool(callId, toolName, result.output()));
    }

    @Override
    public synchronized void maybeCompact() {
        if (messages.size() > maxMessages) {
            log.warn("Context contains {} messages (limit {}). Compaction not yet implemented.",
                    messages.size(), maxMessages);
        }
    }
}