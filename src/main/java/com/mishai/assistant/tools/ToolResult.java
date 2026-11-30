package com.mishai.assistant.tools;

public record ToolResult(boolean isError, String output) {
    public static ToolResult ok(String output) { return new ToolResult(false, output); }
    public static ToolResult error(String message) { return new ToolResult(true, message); }
}