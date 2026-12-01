package com.mishai.assistant.tools.echo;

import com.mishai.assistant.tools.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EchoToolTest {

    @Test
    void echoesProvidedText() {
        ToolResult result = new EchoTool().execute(Map.of("text", "hello"));
        assertThat(result.isError()).isFalse();
        assertThat(result.output()).isEqualTo("echo: hello");
    }

    @Test
    void missingTextReturnsError() {
        ToolResult result = new EchoTool().execute(Map.of());
        assertThat(result.isError()).isTrue();
    }
}