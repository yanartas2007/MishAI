package com.mishai.assistant.tools.reminders;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ReminderService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final Path file;
    private final ObjectMapper mapper;
    private final ScheduledExecutorService scheduler;
    private final List<Reminder> reminders = new ArrayList<>();
    private final Map<String, ScheduledFuture<?>> scheduled = new HashMap<>();
    private final List<Consumer<Reminder>> listeners = new CopyOnWriteArrayList<>();
    private boolean closed;
    private boolean started;

    public ReminderService(Path file, ObjectMapper mapper) {
        this.file = Objects.requireNonNull(file).toAbsolutePath().normalize();
        this.mapper = Objects.requireNonNull(mapper);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "mishai-reminders");
            t.setDaemon(true);
            return t;
        });
        load();
    }

    public synchronized Reminder add(String text, Instant when) {
        ensureOpen();
        if (text == null || text.isBlank()) throw new IllegalArgumentException("text обязателен");
        if (when == null || !when.isAfter(Instant.now())) {
            throw new IllegalArgumentException("Время должно быть в будущем");
        }
        Reminder reminder = Reminder.create(text.strip(), when);
        reminders.add(reminder);
        if (started) schedule(reminder);
        save();
        return reminder;
    }

    public synchronized List<Reminder> list() {
        return List.copyOf(reminders);
    }

    public synchronized boolean cancel(String id) {
        if (id == null || id.isBlank()) return false;
        boolean removed = reminders.removeIf(reminder -> reminder.id().equals(id));
        ScheduledFuture<?> future = scheduled.remove(id);
        if (future != null) future.cancel(false);
        if (removed) save();
        return removed;
    }

    public void addListener(Consumer<Reminder> listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /** Starts delivery after application interfaces have registered their listeners. */
    public synchronized void start() {
        ensureOpen();
        if (started) return;
        started = true;
        reminders.forEach(this::schedule);
    }

    private void schedule(Reminder reminder) {
        long delayMs = Math.max(0, Duration.between(Instant.now(), reminder.when()).toMillis());
        ScheduledFuture<?> future = scheduler.schedule(() -> fire(reminder.id()), delayMs, TimeUnit.MILLISECONDS);
        scheduled.put(reminder.id(), future);
    }

    private void fire(String id) {
        Reminder fired;
        synchronized (this) {
            scheduled.remove(id);
            int index = -1;
            for (int i = 0; i < reminders.size(); i++) {
                if (reminders.get(i).id().equals(id)) {
                    index = i;
                    break;
                }
            }
            // A task can already be in the scheduler's queue when it is cancelled.
            // Only a reminder still present in the persisted list may be delivered.
            if (index < 0 || closed) return;
            fired = reminders.remove(index);
            save();
        }

        for (Consumer<Reminder> listener : listeners) {
            try {
                listener.accept(fired);
            } catch (RuntimeException e) {
                log.warn("Reminder listener failed: {}", e.getClass().getSimpleName());
            }
        }
    }

    private synchronized void load() {
        if (!Files.exists(file)) return;
        try {
            List<Reminder> loaded = mapper.readValue(Files.readString(file), new TypeReference<>() {});
            if (loaded == null) return;
            Instant now = Instant.now();
            for (Reminder reminder : loaded) {
                if (reminder != null && reminder.id() != null && !reminder.id().isBlank()
                        && reminder.text() != null && !reminder.text().isBlank()
                        && reminder.when() != null && reminder.when().isAfter(now)) {
                    reminders.add(reminder);
                }
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Не удалось загрузить напоминания: {}", e.getClass().getSimpleName());
        }
    }

    private synchronized void save() {
        Path parent = file.getParent();
        Path temporary = null;
        try {
            if (parent != null) Files.createDirectories(parent);
            String prefix = file.getFileName().toString();
            if (prefix.length() < 3) prefix = (prefix + "___").substring(0, 3);
            temporary = Files.createTempFile(parent, prefix, ".tmp");
            Files.writeString(temporary, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(reminders));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Не удалось сохранить напоминания: {}", e.getClass().getSimpleName());
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException e) {
                    log.debug("Не удалось удалить временный файл напоминаний: {}", e.getMessage());
                }
            }
        }
    }

    private void ensureOpen() {
        if (closed) throw new IllegalStateException("Reminder service is closed");
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        scheduled.values().forEach(future -> future.cancel(false));
        scheduled.clear();
        scheduler.shutdownNow();
    }
}
