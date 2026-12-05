package com.mishai.assistant.interfaces.shared;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.memory.MemorySession;
import java.util.Objects;
import java.util.concurrent.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One owner, one shared dialogue. All changes to the session happen in FIFO order. */
public final class AgentTaskQueue implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(AgentTaskQueue.class);
    private final AgentLoop agent;
    private final MemorySession session;
    private final ExecutorService worker;
    private boolean closed;
    private final CompletableFuture<Void> stopped = new CompletableFuture<>();

    public AgentTaskQueue(AgentLoop agent, MemorySession session, int capacity) {
        this.agent = Objects.requireNonNull(agent);
        this.session = Objects.requireNonNull(session);
        worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity), r -> new Thread(r, "mishai-agent"),
                new ThreadPoolExecutor.AbortPolicy());
    }

    public synchronized CompletableFuture<AgentResponse> submit(String input) {
        Objects.requireNonNull(input);
        String text = input.strip();
        if (closed) return CompletableFuture.completedFuture(AgentResponse.error("Ассистент завершает работу"));
        if (text.isEmpty()) return CompletableFuture.completedFuture(AgentResponse.error("Пустой запрос"));
        var result = new CompletableFuture<AgentResponse>();
        try {
            worker.execute(() -> {
                try {
                    if (text.equalsIgnoreCase("/new")) {
                        session.finish();
                        result.complete(AgentResponse.ok("Новая сессия"));
                    } else {
                        session.begin(text);
                        result.complete(agent.run(text));
                    }
                } catch (RuntimeException e) {
                    log.warn("Agent task failed: {}", e.getClass().getSimpleName());
                    result.complete(AgentResponse.error("Не удалось обработать запрос"));
                }
            });
        } catch (RejectedExecutionException e) {
            result.complete(AgentResponse.error("Очередь заполнена, повторите запрос позже"));
        }
        return result;
    }

    @Override public void close() {
        boolean first;
        synchronized (this) {
            first = !closed;
            if (first) {
                closed = true;
                worker.shutdown();
            }
        }
        if (!first) {
            stopped.join();
            return;
        }
        // Drain before saving: no concurrent mutation of the dialogue during finish().
        boolean interrupted = false;
        while (!worker.isTerminated()) {
            try { worker.awaitTermination(1, TimeUnit.DAYS); }
            catch (InterruptedException e) { interrupted = true; }
        }
        try { session.finish(); }
        finally {
            stopped.complete(null);
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
}
