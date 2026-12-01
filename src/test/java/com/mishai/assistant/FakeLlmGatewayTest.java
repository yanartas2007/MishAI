package com.mishai.assistant;

import com.mishai.assistant.llm.ChatRequest;
import com.mishai.assistant.llm.ChatResponse;
import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.llm.Usage;
import com.mishai.assistant.tools.ToolCall;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FakeLlmGatewayTest {

    private final ChatRequest emptyRequest = new ChatRequest(List.of(), List.of());

    @Test
    void returnsScriptedResponsesInOrder() {
        FakeLlmGateway gw = new FakeLlmGateway()
                .enqueueText("first")
                .enqueueText("second");

        assertThat(gw.chat(emptyRequest).content()).isEqualTo("first");
        assertThat(gw.chat(emptyRequest).content()).isEqualTo("second");
        assertThat(gw.pendingScripted()).isZero();
    }

    @Test
    void usesFallbackWhenQueueIsEmpty() {
        FakeLlmGateway gw = new FakeLlmGateway(
                req -> new ChatResponse("fallback", List.of(), new Usage(0, 0, 0)));

        assertThat(gw.chat(emptyRequest).content()).isEqualTo("fallback");
    }

    @Test
    void enqueueToolCallProducesToolCall() {
        FakeLlmGateway gw = new FakeLlmGateway()
                .enqueueToolCall("call-1", "echo", Map.of("text", "hi"));

        ChatResponse resp = gw.chat(emptyRequest);

        assertThat(resp.hasToolCalls()).isTrue();
        ToolCall call = resp.toolCalls().get(0);
        assertThat(call.id()).isEqualTo("call-1");
        assertThat(call.name()).isEqualTo("echo");
        assertThat(call.arguments()).containsEntry("text", "hi");
    }
}