package com.mishai.assistant.observability;

import com.mishai.assistant.llm.Usage;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class TokenUsageTracker {

    private final AtomicLong calls = new AtomicLong();
    private final AtomicLong promptTokens = new AtomicLong();
    private final AtomicLong completionTokens = new AtomicLong();
    private final AtomicLong totalTokens = new AtomicLong();
    private final Map<String, ModelUsage> perModel = new ConcurrentHashMap<>();

    public void record(String model, Usage usage) {
        if (usage == null) return;
        calls.incrementAndGet();
        promptTokens.addAndGet(usage.promptTokens());
        completionTokens.addAndGet(usage.completionTokens());
        totalTokens.addAndGet(usage.totalTokens());
        if (model != null && !model.isBlank()) {
            perModel.computeIfAbsent(model, k -> new ModelUsage())
                    .add(usage);
        }
    }

    public String report() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Token usage ===\n");
        sb.append("calls: ").append(calls.get()).append("\n");
        sb.append("prompt_tokens: ").append(promptTokens.get()).append("\n");
        sb.append("completion_tokens: ").append(completionTokens.get()).append("\n");
        sb.append("total_tokens: ").append(totalTokens.get()).append("\n");
        if (!perModel.isEmpty()) {
            sb.append("--- per model ---\n");
            perModel.forEach((model, mu) -> sb.append(model).append(": ").append(mu).append("\n"));
        }
        return sb.toString();
    }

    private static final class ModelUsage {
        long calls, prompt, completion, total;
        void add(Usage u) {
            calls++;
            prompt += u.promptTokens();
            completion += u.completionTokens();
            total += u.totalTokens();
        }
        @Override public String toString() {
            return "calls=" + calls + ", prompt=" + prompt + ", completion=" + completion + ", total=" + total;
        }
    }
}