package com.mishai.assistant.llm;

public interface LlmGateway {
    ChatResponse chat(ChatRequest request) throws LlmGatewayException;
    default float[] embed(String model, String text) {
        throw new LlmGatewayException("Embeddings are not supported by this gateway");
    }
}
