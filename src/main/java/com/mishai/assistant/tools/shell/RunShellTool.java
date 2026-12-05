package com.mishai.assistant.tools.shell;

import com.mishai.assistant.sandbox.ContainerExecutor;
import com.mishai.assistant.tools.*;
import java.io.IOException;
import java.util.Map;

public class RunShellTool implements Tool {
    private final ContainerExecutor executor;
    public RunShellTool(ContainerExecutor executor) { this.executor = executor; }
    @Override public ToolDefinition definition() {
        return new ToolDefinition("run_shell", "Запускает команду в изолированном Docker-контейнере, в /workspace, без сети.",
                Map.of("type", "object", "properties", Map.of("command", Map.of("type", "string")),
                        "required", new String[]{"command"}, "additionalProperties", false));
    }
    @Override public ToolResult execute(Map<String, Object> arguments) {
        if (!(arguments.get("command") instanceof String command) || command.isBlank()) {
            return ToolResult.error("Параметр command обязателен");
        }
        try {
            var result = executor.execute(command);
            String output = "exitCode=" + result.exitCode() + "\n" + result.output();
            if (result.timedOut()) return ToolResult.error("Timeout\n" + output);
            return result.exitCode() == 0 ? ToolResult.ok(output) : ToolResult.error(output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ToolResult.error("Shell interrupted");
        } catch (IOException | IllegalArgumentException e) {
            return ToolResult.error("Sandbox: " + e.getMessage());
        }
    }
}
