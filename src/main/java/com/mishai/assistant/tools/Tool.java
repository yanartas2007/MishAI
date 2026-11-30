package com.mishai.assistant.tools;

import java.util.Map;

public interface Tool {
    ToolDefinition definition();
    ToolResult execute(Map<String, Object> arguments);
}
