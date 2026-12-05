package com.mishai.assistant.memory;

import com.mishai.assistant.llm.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;

/** CLI session lifecycle. Memory failures never prevent normal chat. */
public class MemorySession {
    private static final Logger log = LoggerFactory.getLogger(MemorySession.class);
    private final ShortTermMemory context;
    private final LongTermMemory memory;
    private final LlmGateway gateway;
    private final String prompt;
    private final boolean enabled;
    private boolean started;

    public MemorySession(ShortTermMemory context, LongTermMemory memory, LlmGateway gateway,
                         String prompt, boolean enabled) {
        this.context = context;
        this.memory = memory;
        this.gateway = gateway;
        this.prompt = prompt;
        this.enabled = enabled;
    }

    public void begin(String firstInput) {
        if (started) return;
        started = true;
        if (!enabled) return;
        try { context.reset(String.join("\n", memory.recall(firstInput))); }
        catch (RuntimeException e) { log.warn("Memory recall failed: {}", e.getClass().getSimpleName()); }
    }

    public void finish() {
        if (!started) return;
        try {
            if (enabled) {
                String transcript = context.sessionTranscript();
                if (!transcript.isBlank()) {
                    // Bound the extraction request; recent facts have priority.
                    if (transcript.length() > 16_000) transcript = transcript.substring(transcript.length() - 16_000);
                    ChatResponse response = gateway.chat(new ChatRequest(List.of(new ChatMessage.System(prompt),
                            new ChatMessage.User(transcript)), List.of()));
                    if (!response.hasToolCalls() && response.content() != null) {
                        String fact = response.content().strip();
                        if (!fact.isBlank() && !fact.equalsIgnoreCase("NONE")) memory.remember(fact);
                    }
                }
            }
        } catch (RuntimeException e) { log.warn("Memory save failed: {}", e.getClass().getSimpleName()); }
        finally { context.reset(""); started = false; }
    }
}
