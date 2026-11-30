package com.mishai.assistant.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SimpleToolRegistry implements ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(SimpleToolRegistry.class);

    private final Map<String, Tool> tools = new LinkedHashMap<>();

    public void register(Tool tool) {
        String name = tool.definition().name();
        if (tools.putIfAbsent(name, tool) != null) {
            throw new IllegalStateException("Duplicate tool: " + name);
        }
        log.info("Registered tool: {}", name);
    }

    @Override
    public List<ToolDefinition> definitions() {
        return tools.values().stream().map(Tool::definition).toList();
    }

    @Override
    public ToolResult execute(ToolCall call) {
        Tool tool = tools.get(call.name());
        if (tool == null) {
            return ToolResult.error("Unknown tool: " + call.name());
        }
        try {
            return tool.execute(call.arguments());
        } catch (Exception e) {
            log.error("Tool {} threw exception", call.name(), e);
            return ToolResult.error("Tool " + call.name() + " failed: " + e.getMessage());
        }
    }

    public Collection<Tool> all() {
        return tools.values();
    }
}