package com.mishai.assistant.observability;

import com.mishai.assistant.llm.*;

public class UsageTrackingLlmGateway implements LlmGateway {

    private final LlmGateway delegate;
    private final TokenUsageTracker tracker;

    public UsageTrackingLlmGateway(LlmGateway delegate, TokenUsageTracker tracker) {
        this.delegate = delegate;
        this.tracker = tracker;
    }

    @Override
    public ChatResponse chat(ChatRequest request) throws LlmGatewayException {
        ChatResponse response = delegate.chat(request);
        String model = request.model() == null || request.model().isBlank()
                ? "default" : request.model();
        tracker.record(model, response.usage());
        return response;
    }

    @Override
    public float[] embed(String model, String text) {
        return delegate.embed(model, text);
    }
}