package com.mishai.assistant.tools.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/** Adapts a remote MCP tool to the same interface as native tools. */
public final class McpToolAdapter implements Tool {
    private static final int OUTPUT_LIMIT = 12_000;
    private final String remoteName;
    private final ToolDefinition definition;
    private final Function<McpSchema.CallToolRequest, McpSchema.CallToolResult> caller;
    private final ObjectMapper mapper;

    public McpToolAdapter(String server, McpSchema.Tool remote,
                          Function<McpSchema.CallToolRequest, McpSchema.CallToolResult> caller, ObjectMapper mapper) {
        remoteName = remote.name();
        String name = "mcp_" + server + "_" + remoteName;
        if (!name.matches("[a-zA-Z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Invalid LLM tool name: " + name);
        }
        definition = new ToolDefinition(name, Objects.requireNonNullElse(remote.description(), "MCP tool " + remoteName),
                Objects.requireNonNull(remote.inputSchema()));
        this.caller = caller;
        this.mapper = mapper;
    }

    @Override public ToolDefinition definition() { return definition; }

    @Override public ToolResult execute(Map<String, Object> arguments) {
        try {
            var result = caller.apply(McpSchema.CallToolRequest.builder(remoteName)
                    .arguments(arguments == null ? Map.of() : arguments).build());
            StringBuilder output = new StringBuilder();
            if (result.content() != null) {
                for (var content : result.content()) {
                    if (output.length() > OUTPUT_LIMIT) break;
                    if (content instanceof McpSchema.TextContent text) output.append(text.text()).append('\n');
                    else output.append("[Нетекстовый результат MCP пропущен]\n");
                }
            }
            if (result.structuredContent() != null && output.length() <= OUTPUT_LIMIT) {
                output.append(mapper.writeValueAsString(result.structuredContent()));
            }
            String text = output.toString().strip();
            if (text.isEmpty()) text = "MCP: пустой результат";
            if (text.length() > OUTPUT_LIMIT) {
                int end = OUTPUT_LIMIT;
                if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
                text = text.substring(0, end) + "\n[Результат обрезан]";
            }
            return Boolean.TRUE.equals(result.isError()) ? ToolResult.error(text) : ToolResult.ok(text);
        } catch (Exception e) {
            return ToolResult.error("MCP call failed: " + e.getClass().getSimpleName());
        }
    }
}
