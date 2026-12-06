package com.mishai.assistant.observability;

import com.mishai.assistant.llm.ChatRequest;
import com.mishai.assistant.llm.ChatResponse;
import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.llm.Usage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TokenUsageTrackerTest {

    @Test
    void aggregatesTotalsAndSortsModelBreakdown() {
        TokenUsageTracker tracker = new TokenUsageTracker();
        tracker.record("zeta", new Usage(10, 5, 15));
        tracker.record("alpha", new Usage(4, 6, 10));
        tracker.record("zeta", new Usage(2, 3, 5));
        tracker.record("ignored", null);

        String report = tracker.report();
        assertTrue(report.contains("calls: 3"));
        assertTrue(report.contains("prompt_tokens: 16"));
        assertTrue(report.contains("completion_tokens: 14"));
        assertTrue(report.contains("total_tokens: 30"));
        assertTrue(report.indexOf("alpha:") < report.indexOf("zeta:"));
        assertTrue(report.contains("zeta: calls=2, prompt=12, completion=8, total=20"));
    }

    @Test
    void usageWrapperUsesConfiguredModelWhenRequestDoesNotOverrideIt() {
        TokenUsageTracker tracker = new TokenUsageTracker();
        var fake = new FakeLlmGateway(request -> new ChatResponse("ok", List.of(), new Usage(3, 2, 5)));
        var gateway = new UsageTrackingLlmGateway(fake, tracker, "deepseek-flash");

        gateway.chat(new ChatRequest(List.of(), List.of()));

        assertTrue(tracker.report().contains("deepseek-flash: calls=1, prompt=3, completion=2, total=5"));
    }
}
