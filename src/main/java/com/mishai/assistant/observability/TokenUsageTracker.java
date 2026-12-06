package com.mishai.assistant.observability;

import com.mishai.assistant.llm.Usage;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Thread-safe in-memory accounting of token usage reported by the LLM gateway. */
@Component
public class TokenUsageTracker {

    private final LongAdder calls = new LongAdder();
    private final LongAdder promptTokens = new LongAdder();
    private final LongAdder completionTokens = new LongAdder();
    private final LongAdder totalTokens = new LongAdder();
    private final Map<String, ModelUsage> perModel = new ConcurrentHashMap<>();

    public void record(String model, Usage usage) {
        if (usage == null) return;
        calls.increment();
        promptTokens.add(Math.max(0, usage.promptTokens()));
        completionTokens.add(Math.max(0, usage.completionTokens()));
        totalTokens.add(Math.max(0, usage.totalTokens()));
        String modelName = model == null || model.isBlank() ? "unknown" : model;
        perModel.computeIfAbsent(modelName, ignored -> new ModelUsage()).add(usage);
    }

    public String report() {
        StringBuilder report = new StringBuilder("=== Token usage (since startup) ===\n");
        report.append("calls: ").append(calls.sum()).append('\n');
        report.append("prompt_tokens: ").append(promptTokens.sum()).append('\n');
        report.append("completion_tokens: ").append(completionTokens.sum()).append('\n');
        report.append("total_tokens: ").append(totalTokens.sum()).append('\n');
        if (!perModel.isEmpty()) {
            report.append("--- per model ---\n");
            new TreeMap<>(perModel).forEach((model, usage) ->
                    report.append(model).append(": ").append(usage).append('\n'));
        }
        return report.toString();
    }

    /** Approximate live snapshot: counters may advance concurrently. */
    public record Counts(long calls, long prompt, long completion, long total) {}
    public record Snapshot(long calls, long prompt, long completion, long total, Map<String, Counts> models) {}

    public Snapshot snapshot() {
        Map<String, Counts> models = new TreeMap<>();
        perModel.forEach((name, value) -> models.put(name, new Counts(value.calls.sum(),
                value.prompt.sum(), value.completion.sum(), value.total.sum())));
        return new Snapshot(calls.sum(), promptTokens.sum(), completionTokens.sum(), totalTokens.sum(),
                java.util.Collections.unmodifiableMap(models));
    }

    private static final class ModelUsage {
        private final LongAdder calls = new LongAdder();
        private final LongAdder prompt = new LongAdder();
        private final LongAdder completion = new LongAdder();
        private final LongAdder total = new LongAdder();

        void add(Usage usage) {
            calls.increment();
            prompt.add(Math.max(0, usage.promptTokens()));
            completion.add(Math.max(0, usage.completionTokens()));
            total.add(Math.max(0, usage.totalTokens()));
        }

        @Override
        public String toString() {
            return "calls=" + calls.sum() + ", prompt=" + prompt.sum()
                    + ", completion=" + completion.sum() + ", total=" + total.sum();
        }
    }
}
