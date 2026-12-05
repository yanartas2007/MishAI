package com.mishai.assistant.tools.reminders;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ReminderService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final Path file;
    private final ObjectMapper mapper;
    private final ScheduledExecutorService scheduler;
    private final List<Reminder> reminders = new ArrayList<>();
    private final List<Consumer<Reminder>> listeners = new CopyOnWriteArrayList<>();

    public ReminderService(Path file, ObjectMapper mapper) {
        this.file = file;
        this.mapper = mapper;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "mishai-reminders");
            t.setDaemon(true);
            return t;
        });
        load();
    }

    public synchronized Reminder add(String text, Instant when) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("text обязателен");
        if (when == null || !when.isAfter(Instant.now())) throw new IllegalArgumentException("Время должно быть в будущем");
        Reminder r = Reminder.create(text, when);
        reminders.add(r);
        schedule(r);
        save();
        return r;
    }

    public synchronized List<Reminder> list() { return List.copyOf(reminders); }

    public synchronized boolean cancel(String id) {
        boolean removed = reminders.removeIf(r -> r.id().equals(id));
        if (removed) save();
        return removed;
    }

    public void addListener(Consumer<Reminder> listener) { listeners.add(listener); }

    private void schedule(Reminder r) {
        long delayMs = Math.max(0, Duration.between(Instant.now(), r.when()).toMillis());
        scheduler.schedule(() -> fire(r), delayMs, TimeUnit.MILLISECONDS);
    }

    private synchronized void fire(Reminder r) {
        reminders.remove(r);
        save();
        for (Consumer<Reminder> l : listeners) {
            try { l.accept(r); }
            catch (RuntimeException e) { log.warn("Reminder listener failed: {}", e.getMessage()); }
        }
    }

    private void load() {
        if (!Files.exists(file)) return;
        try {
            List<Reminder> loaded = mapper.readValue(Files.readString(file),
                    new TypeReference<List<Reminder>>() {});
            Instant now = Instant.now();
            for (Reminder r : loaded) {
                if (r.when().isAfter(now)) {
                    reminders.add(r);
                    schedule(r);
                }
            }
        } catch (IOException e) {
            log.warn("Не удалось загрузить напоминания: {}", e.getMessage());
        }
    }

    private synchronized void save() {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(reminders));
        } catch (IOException e) {
            log.warn("Не удалось сохранить напоминания: {}", e.getMessage());
        }
    }

    @Override
    public void close() { scheduler.shutdownNow(); }
}