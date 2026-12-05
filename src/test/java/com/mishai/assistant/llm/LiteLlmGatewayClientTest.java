package com.mishai.assistant.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.config.AssistantProperties;
import com.mishai.assistant.tools.ToolDefinition;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LiteLlmGatewayClientTest {

    private MockWebServer mockServer;

    @BeforeEach
    void setUp() throws IOException {
        mockServer = new MockWebServer();
        mockServer.start();
    }

    @AfterEach
    void tearDown() throws IOException {
        mockServer.close();
    }

    @Test
    void sendsCorrectRequestBodyWithTools() throws Exception {
        mockServer.enqueue(jsonResponse("""
                {"choices":[{"message":{"role":"assistant","content":"hi"}}],
                 "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
                """));

        newClient().chat(new ChatRequest(
                List.of(new ChatMessage.User("hello")),
                List.of(new ToolDefinition("echo", "Echo", Map.of("type", "object")))
        ));

        RecordedRequest request = mockServer.takeRequest();
        assertThat(request.getHeaders().get("Authorization")).isEqualTo("Bearer test-key");

        var body = new ObjectMapper().readTree(Objects.requireNonNull(request.getBody()).utf8());
        assertThat(body.get("model").asText()).isEqualTo("test-model");
        assertThat(body.get("messages").get(0).get("content").asText()).isEqualTo("hello");
        assertThat(body.get("tools").get(0).get("function").get("name").asText()).isEqualTo("echo");
    }

    @Test
    void parsesTextResponse() {
        mockServer.enqueue(jsonResponse("""
                {"choices":[{"message":{"role":"assistant","content":"hello"}}],
                 "usage":{"prompt_tokens":1,"completion_tokens":2,"total_tokens":3}}
                """));

        ChatResponse resp = newClient().chat(simpleRequest());

        assertThat(resp.content()).isEqualTo("hello");
        assertThat(resp.hasToolCalls()).isFalse();
        assertThat(resp.usage().totalTokens()).isEqualTo(3);
    }

    @Test
    void parsesToolCallResponse() {
        mockServer.enqueue(jsonResponse("""
                {"choices":[{"message":{"role":"assistant","content":null,
                  "tool_calls":[{"id":"call-1","type":"function",
                    "function":{"name":"echo","arguments":"{\\"text\\":\\"hi\\"}"}}]}}],
                 "usage":{}}
                """));

        ChatResponse resp = newClient().chat(simpleRequest());

        assertThat(resp.hasToolCalls()).isTrue();
        assertThat(resp.toolCalls().get(0).id()).isEqualTo("call-1");
        assertThat(resp.toolCalls().get(0).name()).isEqualTo("echo");
        assertThat(resp.toolCalls().get(0).arguments()).containsEntry("text", "hi");
    }

    @Test
    void throwsLlmGatewayExceptionOnServerError() {
        mockServer.enqueue(new MockResponse.Builder()
                .code(500)
                .body("boom")
                .build());

        assertThatThrownBy(() -> newClient().chat(simpleRequest()))
                .isInstanceOf(LlmGatewayException.class)
                .hasMessageContaining("500");
    }

    @Test
    void serializesToolResultMessagesCorrectly() throws Exception {
        mockServer.enqueue(jsonResponse("""
                {"choices":[{"message":{"role":"assistant","content":"ok"}}],"usage":{}}
                """));

        newClient().chat(new ChatRequest(
                List.of(
                        new ChatMessage.Assistant("", List.of(
                                new com.mishai.assistant.tools.ToolCall(
                                        "call-1", "echo", Map.of("text", "x")))),
                        new ChatMessage.Tool("call-1", "echo", "echo: x")
                ),
                List.of()
        ));

        var body = new ObjectMapper().readTree(
                Objects.requireNonNull(mockServer.takeRequest().getBody()).utf8());
        var toolCallWire = body.get("messages").get(0).get("tool_calls").get(0);
        assertThat(toolCallWire.get("id").asText()).isEqualTo("call-1");
        assertThat(toolCallWire.get("function").get("name").asText()).isEqualTo("echo");

        var toolMsg = body.get("messages").get(1);
        assertThat(toolMsg.get("role").asText()).isEqualTo("tool");
        assertThat(toolMsg.get("tool_call_id").asText()).isEqualTo("call-1");
        assertThat(toolMsg.get("content").asText()).isEqualTo("echo: x");
    }

    @Test
    void sendsEmbeddingThroughSameGateway() throws Exception {
        mockServer.enqueue(jsonResponse("""
                {"data":[{"embedding":[0.25,0.5,-0.75]}]}
                """));
        assertThat(newClient().embed("embed-model", "fact")).containsExactly(0.25f, 0.5f, -0.75f);
        var request = mockServer.takeRequest();
        assertThat(request.getHeaders().get("Authorization")).isEqualTo("Bearer test-key");
        var body = new ObjectMapper().readTree(Objects.requireNonNull(request.getBody()).utf8());
        assertThat(body.path("model").asText()).isEqualTo("embed-model");
        assertThat(body.path("input").asText()).isEqualTo("fact");
    }

    private LiteLlmGatewayClient newClient() {
        AssistantProperties.Llm props = new AssistantProperties.Llm(
                mockServer.url("/").toString(), "test-key", "test-model", 5);
        return new LiteLlmGatewayClient(WebClient.builder(), props, new ObjectMapper());
    }

    private ChatRequest simpleRequest() {
        return new ChatRequest(List.of(new ChatMessage.User("hi")), List.of());
    }

    private MockResponse jsonResponse(String body) {
        return new MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body(body)
                .build();
    }
}