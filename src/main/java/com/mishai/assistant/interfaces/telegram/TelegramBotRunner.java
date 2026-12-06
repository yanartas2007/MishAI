package com.mishai.assistant.interfaces.telegram;

import com.mishai.assistant.config.AssistantProperties.Telegram;
import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.request.SendMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayList;
import java.util.List;

public final class TelegramBotRunner implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(TelegramBotRunner.class);
    private final Telegram config;
    private final AgentTaskQueue queue;
    private final TokenUsageTracker usageTracker;
    private TelegramBot bot;

    public TelegramBotRunner(Telegram config, AgentTaskQueue queue) {
        this(config, queue, null);
    }

    public TelegramBotRunner(Telegram config, AgentTaskQueue queue, TokenUsageTracker usageTracker) {
        this.config = config;
        this.queue = queue;
        this.usageTracker = usageTracker;
    }

    public synchronized void start() {
        if (!config.enabled() || bot != null) return;
        if (config.token().isBlank() || config.ownerId() <= 0) {
            throw new IllegalStateException("Telegram requires TELEGRAM_BOT_TOKEN and TELEGRAM_OWNER_ID");
        }
        TelegramBot active = new TelegramBot(config.token());
        bot = active;
        try {
            if (!active.execute(new com.pengrad.telegrambot.request.GetMe()).isOk()) {
                throw new IllegalStateException("Telegram bot authorization failed");
            }
            active.setUpdatesListener(updates -> {
                for (var update : updates) {
                    var message = update.message();
                    if (message == null || message.from() == null || message.chat() == null) continue;
                    if (!TelegramAccess.allowed(config.ownerId(), message.from().id(), message.chat().id(),
                            message.chat().type() == Chat.Type.Private)) continue;
                    String text = message.text();
                    if (text == null || text.isBlank()) continue;
                    try {
                        String reply;
                        if (text.equals("/start") || text.equals("/help")) {
                            reply = "МИИША: общий диалог с CLI. /new — начать новую сессию; /stats — статистика токенов.";
                        } else if (text.equals("/stats") && usageTracker != null) {
                            reply = usageTracker.report();
                        } else {
                            reply = format(queue.submit(text).join());
                        }
                        for (String part : split(reply, 4000)) {
                            if (!active.execute(new SendMessage(message.chat().id(), part)).isOk()) {
                                log.warn("Telegram send failed");
                                break;
                            }
                        }
                    } catch (RuntimeException e) {
                        log.warn("Telegram update failed: {}", e.getClass().getSimpleName());
                    }
                }
                // Acknowledge processed updates; no durable exactly-once guarantee.
                return UpdatesListener.CONFIRMED_UPDATES_ALL;
            }, error -> log.warn("Telegram polling failed"));
            log.info("Telegram polling started");
        } catch (RuntimeException e) {
            close();
            // Avoid leaking tokens embedded in HTTP exception messages.
            throw new IllegalStateException("Cannot start Telegram bot; verify token and network");
        }
    }

    private static String format(AgentResponse response) {
        return switch (response) {
            case AgentResponse.Ok ok -> ok.text() == null || ok.text().isBlank() ? "(Пустой ответ)" : ok.text();
            case AgentResponse.Error error -> "Ошибка: " + error.message();
        };
    }

    /** Sends a proactive reminder to the configured owner, if Telegram is running. */
    public void notifyOwner(String text) {
        TelegramBot active;
        synchronized (this) {
            active = bot;
        }
        if (active == null || text == null || text.isBlank()) return;
        try {
            var response = active.execute(new SendMessage(config.ownerId(), text));
            if (!response.isOk()) log.warn("Telegram reminder delivery failed");
        } catch (RuntimeException e) {
            log.warn("Telegram reminder delivery failed: {}", e.getClass().getSimpleName());
        }
    }

    static List<String> split(String text, int limit) {
        if (limit < 2) throw new IllegalArgumentException("limit must be >= 2");
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < text.length();) {
            int end = Math.min(start + limit, text.length());
            if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
            parts.add(text.substring(start, end));
            start = end;
        }
        return parts;
    }

    @Override public synchronized void close() {
        if (bot == null) return;
        TelegramBot active = bot;
        bot = null;
        try { active.removeGetUpdatesListener(); }
        finally { active.shutdown(); }
    }
}
