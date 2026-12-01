package com.mishai.assistant.tools;

import com.mishai.assistant.tools.echo.EchoTool;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimpleToolRegistryTest {

    @Test
    void registersAndListsDefinitions() {
        SimpleToolRegistry reg = new SimpleToolRegistry();
        reg.register(new EchoTool());

        assertThat(reg.definitions())
                .hasSize(1)
                .extracting(ToolDefinition::name)
                .containsExactly("echo");
    }

    @Test
    void rejectsDuplicateNames() {
        SimpleToolRegistry reg = new SimpleToolRegistry();
        reg.register(new EchoTool());

        assertThatThrownBy(() -> reg.register(new EchoTool()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("echo");
    }

    @Test
    void unknownToolReturnsError() {
        SimpleToolRegistry reg = new SimpleToolRegistry();
        ToolResult result = reg.execute(new ToolCall("c1", "nope", Map.of()));

        assertThat(result.isError()).isTrue();
        assertThat(result.output()).contains("Unknown tool");
    }

    @Test
    void toolExceptionBecomesError() {
        SimpleToolRegistry reg = new SimpleToolRegistry();
        reg.register(new Tool() {
            @Override public ToolDefinition definition() {
                return new ToolDefinition("bad", "", Map.of());
            }
            @Override public ToolResult execute(Map<String, Object> args) {
                throw new RuntimeException("kaboom");
            }
        });

        ToolResult result = reg.execute(new ToolCall("c1", "bad", Map.of()));

        assertThat(result.isError()).isTrue();
        assertThat(result.output()).contains("kaboom");
    }
}