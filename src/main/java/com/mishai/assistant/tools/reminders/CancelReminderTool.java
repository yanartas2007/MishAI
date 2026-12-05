package com.mishai.assistant.tools.reminders;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.Map;

public class CancelReminderTool implements Tool {

    private final ReminderService service;

    public CancelReminderTool(ReminderService service) { this.service = service; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition("cancel_reminder",
                "Отменяет напоминание по id.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "id", Map.of("type", "string", "description", "Идентификатор напоминания")
                        ),
                        "required", new String[]{"id"}
                ));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String id = (String) args.get("id");
        if (id == null || id.isBlank()) return ToolResult.error("id обязателен");
        return service.cancel(id)
                ? ToolResult.ok("Напоминание отменено")
                : ToolResult.error("Напоминание с id=" + id + " не найдено");
    }
}