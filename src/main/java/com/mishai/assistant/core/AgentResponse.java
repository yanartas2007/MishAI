package com.mishai.assistant.core;

public sealed interface AgentResponse {
    record Ok(String text) implements AgentResponse {}
    record Error(String message) implements AgentResponse {}

    static AgentResponse ok(String text) { return new Ok(text); }
    static AgentResponse error(String message) { return new Error(message); }
}