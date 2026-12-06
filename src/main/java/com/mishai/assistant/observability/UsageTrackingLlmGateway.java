package com.mishai.assistant.observability;

import com.mishai.assistant.llm.ChatRequest;
import com.mishai.assistant.llm.ChatResponse;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.llm.LlmGatewayException;

import java.util.Objects;

public class UsageTrackingLlmGateway implements LlmGateway {

    private final LlmGateway delegate;
    private final TokenUsageTracker tracker;
    private final String defaultModel;

    public UsageTrackingLlmGateway(LlmGateway delegate, TokenUsageTracker tracker) {
        this(delegate, tracker, "default");
    }

    public UsageTrackingLlmGateway(LlmGateway delegate, TokenUsageTracker tracker, String defaultModel) {
        this.delegate = Objects.requireNonNull(delegate);
        this.tracker = Objects.requireNonNull(tracker);
        this.defaultModel = defaultModel == null || defaultModel.isBlank() ? "default" : defaultModel;
    }

    @Override
    public ChatResponse chat(ChatRequest request) throws LlmGatewayException {
        ChatResponse response = delegate.chat(request);
        String model = request.model() == null || request.model().isBlank()
                ? defaultModel : request.model();
        tracker.record(model, response.usage());
        return response;
    }

    @Override
    public float[] embed(String model, String text) {
        return delegate.embed(model, text);
    }
}
