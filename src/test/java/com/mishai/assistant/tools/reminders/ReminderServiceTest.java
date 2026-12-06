package com.mishai.assistant.tools.reminders;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ReminderServiceTest {

    @TempDir
    Path temp;

    private ObjectMapper mapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    @Test
    void cancelledReminderIsNotDelivered() throws Exception {
        Path file = temp.resolve("reminders.json");
        CountDownLatch delivered = new CountDownLatch(1);
        try (var service = new ReminderService(file, mapper())) {
            service.addListener(ignored -> delivered.countDown());
            service.start();
            Reminder reminder = service.add("cancel me", Instant.now().plusSeconds(2));

            assertTrue(service.cancel(reminder.id()));
            assertFalse(service.cancel(reminder.id()));
            assertFalse(delivered.await(2200, TimeUnit.MILLISECONDS));
            assertTrue(service.list().isEmpty());
        }
    }

    @Test
    void dueReminderIsRemovedAndDeliveredExactlyOnce() throws Exception {
        Path file = temp.resolve("reminders.json");
        CountDownLatch delivered = new CountDownLatch(1);
        AtomicInteger deliveries = new AtomicInteger();
        try (var service = new ReminderService(file, mapper())) {
            service.addListener(ignored -> {
                deliveries.incrementAndGet();
                delivered.countDown();
            });
            service.start();
            service.add("notify me", Instant.now().plusMillis(150));

            assertTrue(delivered.await(3, TimeUnit.SECONDS));
            assertTrue(service.list().isEmpty());
            assertEquals(1, deliveries.get());
        }
    }

    @Test
    void pendingRemindersSurviveServiceRestart() {
        Path file = temp.resolve("reminders.json");
        Reminder created;
        try (var service = new ReminderService(file, mapper())) {
            created = service.add("persist me", Instant.now().plusSeconds(3600));
        }

        try (var reopened = new ReminderService(file, mapper())) {
            assertEquals(1, reopened.list().size());
            assertEquals(created.id(), reopened.list().getFirst().id());
            assertEquals("persist me", reopened.list().getFirst().text());
        }
    }

    @Test
    void restoredReminderIsScheduledWhenServiceStarts() throws Exception {
        Path file = temp.resolve("reminders.json");
        try (var first = new ReminderService(file, mapper())) {
            first.add("after restart", Instant.now().plusSeconds(2));
        }

        CountDownLatch delivered = new CountDownLatch(1);
        try (var reopened = new ReminderService(file, mapper())) {
            reopened.addListener(ignored -> delivered.countDown());
            reopened.start();
            assertTrue(delivered.await(3, TimeUnit.SECONDS));
            assertTrue(reopened.list().isEmpty());
        }
    }

    @Test
    void rejectsBlankTextAndPastTime() {
        try (var service = new ReminderService(temp.resolve("reminders.json"), mapper())) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.add("  ", Instant.now().plusSeconds(10)));
            assertThrows(IllegalArgumentException.class,
                    () -> service.add("past", Instant.now().minusSeconds(1)));
        }
    }
}
