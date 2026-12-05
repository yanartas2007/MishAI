package com.mishai.assistant.tools.calendar;

import biweekly.Biweekly;
import biweekly.ICalendar;
import biweekly.component.VEvent;
import biweekly.property.DateStart;
import biweekly.property.Summary;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class IcsCalendarTool implements Tool {

    private final IcsSource source;
    private final String toolName;
    private final String toolDescription;
    private final ZoneId zone;

    public IcsCalendarTool(IcsSource source, String toolName, String toolDescription) {
        this(source, toolName, toolDescription, ZoneId.systemDefault());
    }

    public IcsCalendarTool(IcsSource source, String toolName, String toolDescription, ZoneId zone) {
        this.source = source;
        this.toolName = toolName;
        this.toolDescription = toolDescription;
        this.zone = zone;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(toolName, toolDescription, Map.of(
                "type", "object",
                "properties", Map.of(
                        "days", Map.of("type", "integer",
                                "description", "Сколько дней вперёд показать (1–30)", "default", 7)
                )
        ));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        int days = Math.min(30, Math.max(1, args.get("days") instanceof Number n ? n.intValue() : 7));
        try (InputStream in = source.open()) {
            ICalendar ical = Biweekly.parse(in).first();
            if (ical == null) return ToolResult.error("ICS пустой или невалидный");
            LocalDate today = LocalDate.now(zone);
            LocalDate until = today.plusDays(days);
            List<String> out = new ArrayList<>();
            for (VEvent e : ical.getEvents()) {
                DateStart ds = e.getDateStart();
                if (ds == null || ds.getValue() == null) continue;
                Instant start = ds.getValue().toInstant();
                LocalDate date = start.atZone(zone).toLocalDate();
                if (date.isBefore(today) || date.isAfter(until)) continue;
                Summary summary = e.getSummary();
                String text = summary == null ? "(без названия)" : summary.getValue();
                out.add(date + " " + start.atZone(zone).toLocalTime() + " — " + text);
            }
            if (out.isEmpty()) return ToolResult.ok("Событий с " + today + " по " + until + " нет");
            out.sort(null);
            return ToolResult.ok(String.join("\n", out));
        } catch (Exception e) {
            return ToolResult.error("Не удалось прочитать календарь: " + e.getMessage());
        }
    }
}