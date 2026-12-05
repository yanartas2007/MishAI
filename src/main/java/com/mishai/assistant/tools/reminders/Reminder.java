package com.mishai.assistant.tools.reminders;

import java.time.Instant;
import java.util.UUID;

public record Reminder(String id, String text, Instant when) {
    public static Reminder create(String text, Instant when) {
        return new Reminder(UUID.randomUUID().toString(), text, when);
    }
}