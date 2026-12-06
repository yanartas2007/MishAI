package com.mishai.assistant.tools.calendar;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class IcsCalendarToolTest {

    @Test
    void returnsEventsInsideRequestedDateRange() {
        LocalDate tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        String date = tomorrow.toString().replace("-", "");
        String calendar = """
                BEGIN:VCALENDAR
                VERSION:2.0
                PRODID:-//MishAI//Test//EN
                BEGIN:VEVENT
                UID:test-event
                DTSTART:%sT090000Z
                SUMMARY:Java seminar
                END:VEVENT
                END:VCALENDAR
                """.formatted(date);
        var tool = new IcsCalendarTool(
                () -> new ByteArrayInputStream(calendar.getBytes(StandardCharsets.UTF_8)),
                "calendar_upcoming", "test calendar", ZoneOffset.UTC);

        var result = tool.execute(Map.of("days", 2));

        assertFalse(result.isError(), result.output());
        assertTrue(result.output().contains("Java seminar"));
        assertTrue(result.output().contains(tomorrow.toString()));
    }

    @Test
    void reportsInvalidCalendarAsToolError() {
        var tool = new IcsCalendarTool(
                () -> { throw new IOException("calendar unavailable"); },
                "calendar_upcoming", "test calendar", ZoneOffset.UTC);

        var result = tool.execute(Map.of());

        assertTrue(result.isError());
    }
}
