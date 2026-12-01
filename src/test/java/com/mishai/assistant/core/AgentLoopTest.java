package com.mishai.assistant.core;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.llm.ChatRequest;
import com.mishai.assistant.llm.ChatResponse;
import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.llm.LlmGatewayException;
import com.mishai.assistant.llm.Usage;
import com.mishai.assistant.tools.SimpleToolRegistry;
import com.mishai.assistant.tools.ToolCall;
import com.mishai.assistant.tools.echo.EchoTool;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentLoopTest {
    @Test
    void returnsTextWhenModelDoesNotCallTools() {
        FakeLlmGateway gateway = new FakeLlmGateway().enqueueText("привет");
        AgentLoop loop = newLoop(gateway, new SimpleToolRegistry(), 5);

        AgentResponse response = loop.run("hi");

        assertThat(response).isEqualTo(AgentResponse.ok("привет"));
        assertThat(gateway.pendingScripted()).isZero();
    }

    @Test
    void executesToolAndReturnsFinalAnswer() {
        FakeLlmGateway gateway = new FakeLlmGateway()
                .enqueueToolCall("call-1", "echo", Map.of("text", "тест"))
                .enqueueText("готово");

        SimpleToolRegistry tools = new SimpleToolRegistry();
        tools.register(new EchoTool());
        InMemoryContextManager ctx = new InMemoryContextManager(100);
        AgentLoop loop = new AgentLoop(gateway, tools, ctx, 5);

        AgentResponse response = loop.run("повтори 'тест'");

        assertThat(response).isEqualTo(AgentResponse.ok("готово"));
        assertThat(ctx.messages()).hasSize(4);
    }

    @Test
    void passesToolErrorBackToModel() {
        FakeLlmGateway gateway = new FakeLlmGateway()
                .enqueueToolCall("call-1", "nonexistent_tool", Map.of())
                .enqueueText("обработал ошибку");

        AgentLoop loop = newLoop(gateway, new SimpleToolRegistry(), 5);

        AgentResponse response = loop.run("сломайся");

        assertThat(response).isEqualTo(AgentResponse.ok("обработал ошибку"));
    }

    @Test
    void returnsErrorWhenGatewayThrows() {
        LlmGateway gateway = mock(LlmGateway.class);
        when(gateway.chat(any())).thenThrow(new LlmGatewayException("network down"));
        AgentLoop loop = newLoop(gateway, new SimpleToolRegistry(), 5);

        AgentResponse response = loop.run("ping");

        assertThat(response).isInstanceOf(AgentResponse.Error.class);
        assertThat(((AgentResponse.Error) response).message()).contains("network down");
    }

    @Test
    void forcesFinalCallWithEmptyToolsAfterMaxIterations() {
        LlmGateway gateway = mock(LlmGateway.class);
        when(gateway.chat(any())).thenAnswer(inv -> new ChatResponse(
                "",
                List.of(new ToolCall("x", "echo", Map.of("text", "loop"))),
                new Usage(1, 1, 2)));

        SimpleToolRegistry tools = new SimpleToolRegistry();
        tools.register(new EchoTool());
        AgentLoop loop = new AgentLoop(gateway, tools, new InMemoryContextManager(100), 3);

        loop.run("зацикли");

        ArgumentCaptor<ChatRequest> captor = ArgumentCaptor.forClass(ChatRequest.class);
        verify(gateway, times(4)).chat(captor.capture());
        List<ChatRequest> calls = captor.getAllValues();

        assertThat(calls.get(0).tools()).isNotEmpty();
        assertThat(calls.get(1).tools()).isNotEmpty();
        assertThat(calls.get(2).tools()).isNotEmpty();
        assertThat(calls.get(3).tools()).isEmpty();
    }

    private AgentLoop newLoop(LlmGateway gateway, SimpleToolRegistry tools, int maxIter) {
        return new AgentLoop(gateway, tools, new InMemoryContextManager(100), maxIter);
    }
}