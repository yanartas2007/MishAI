package com.mishai.assistant.tools;

import java.util.List;

public interface ToolRegistry {
    List<ToolDefinition> definitions();
    ToolResult execute(ToolCall call);
}