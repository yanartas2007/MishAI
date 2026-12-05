package com.mishai.assistant.tools.reminders;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

public class SetReminderTool implements Tool {

    private final ReminderService service;

    public SetReminderTool(ReminderService service) { this.service = service; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "set_reminder",
                "Создаёт напоминание. Время в ISO-8601 с часовым поясом, например 2026-12-06T10:00:00+03:00.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "text", Map.of("type", "string", "description", "Текст напоминания"),
                                "when", Map.of("type", "string",
                                        "description", "Время ISO-8601 с зоной, например 2026-12-06T10:00:00+03:00")
                        ),
                        "required", new String[]{"text", "when"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String text = (String) args.get("text");
        String whenStr = (String) args.get("when");
        if (text == null || whenStr == null) return ToolResult.error("text и when обязательны");
        try {
            Reminder r = service.add(text, OffsetDateTime.parse(whenStr).toInstant());
            return ToolResult.ok("Напоминание создано: \"" + text + "\" в " + r.when()
                    + " (id=" + r.id() + ")");
        } catch (DateTimeParseException e) {
            return ToolResult.error("Неверный формат времени. Пример: 2026-12-06T10:00:00+03:00");
        } catch (IllegalArgumentException e) {
            return ToolResult.error(e.getMessage());
        }
    }
}