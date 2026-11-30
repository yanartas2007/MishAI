package com.mishai.assistant.tools.echo;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.Map;

public class EchoTool implements Tool {

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "echo",
                "Возвращает переданный текст без изменений. Полезно для проверки tool calling.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "text", Map.of("type", "string", "description", "Текст для эха")
                        ),
                        "required", new String[]{"text"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        Object text = arguments.get("text");
        if (text == null) {
            return ToolResult.error("Missing required parameter: text");
        }
        return ToolResult.ok("echo: " + text);
    }
}