package com.mishai.assistant.tools.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.tools.*;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class McpToolAdapterTest {
    private final Map<String, Object> schema = Map.of("type", "object", "properties", Map.of());
    private final McpSchema.Tool remote = McpSchema.Tool.builder("add", schema).description("Addition").build();

    @Test void preservesSchemaAndRemoteNameAndRegistersAsNativeTool() {
        var adapter = new McpToolAdapter("demo", remote, request -> {
            assertEquals("add", request.name());
            assertEquals(Map.of("a", 2, "b", 3), request.arguments());
            return McpSchema.CallToolResult.builder().content(List.of(McpSchema.TextContent.builder("5").build())).isError(false).build();
        }, new ObjectMapper());
        var registry = new SimpleToolRegistry();
        registry.register(adapter);
        assertEquals("mcp_demo_add", adapter.definition().name());
        assertEquals(schema, adapter.definition().parametersSchema());
        assertEquals(ToolResult.ok("5"), registry.execute(new ToolCall("id", "mcp_demo_add", Map.of("a", 2, "b", 3))));
    }

    @Test void propagatesToolErrorsAndConnectionErrors() {
        var adapter = new McpToolAdapter("demo", remote, request -> McpSchema.CallToolResult.builder()
                .content(List.of(McpSchema.TextContent.builder("bad input").build())).isError(true).build(), new ObjectMapper());
        assertEquals(ToolResult.error("bad input"), adapter.execute(Map.of()));
        var offline = new McpToolAdapter("demo", remote, request -> { throw new IllegalStateException("offline"); }, new ObjectMapper());
        assertTrue(offline.execute(Map.of()).isError());
    }
}
