package com.mishai.assistant.tools.reminders;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.List;
import java.util.Map;

public class ListRemindersTool implements Tool {

    private final ReminderService service;

    public ListRemindersTool(ReminderService service) { this.service = service; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition("list_reminders",
                "Показывает все активные напоминания пользователя.",
                Map.of("type", "object", "properties", Map.of()));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        List<Reminder> reminders = service.list();
        if (reminders.isEmpty()) return ToolResult.ok("Активных напоминаний нет");
        StringBuilder sb = new StringBuilder();
        for (Reminder r : reminders) {
            sb.append(r.when()).append(" — ").append(r.text())
                    .append(" (id=").append(r.id()).append(")\n");
        }
        return ToolResult.ok(sb.toString());
    }
}