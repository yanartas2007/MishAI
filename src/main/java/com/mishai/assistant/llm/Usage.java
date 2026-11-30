package com.mishai.assistant.llm;

public record Usage(int promptTokens, int completionTokens, int totalTokens) {}