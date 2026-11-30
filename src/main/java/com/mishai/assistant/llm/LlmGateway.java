package com.mishai.assistant.llm;

public interface LlmGateway {
    ChatResponse chat(ChatRequest request) throws LlmGatewayException;
}
