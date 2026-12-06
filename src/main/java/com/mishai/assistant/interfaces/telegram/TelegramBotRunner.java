package com.mishai.assistant.interfaces.telegram;

import com.mishai.assistant.config.AssistantProperties.Telegram;
import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.presentation.Presentation;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.tools.ToolRegistry;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Chat;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.request.SendChatAction;
import com.pengrad.telegrambot.model.request.ChatAction;
import com.pengrad.telegrambot.model.request.ParseMode;
import com.pengrad.telegrambot.model.request.ReplyKeyboardMarkup;
import com.pengrad.telegrambot.model.request.KeyboardButton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class TelegramBotRunner implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(TelegramBotRunner.class);
    private final Telegram config;
    private final AgentTaskQueue queue;
    private final TokenUsageTracker usageTracker;
    private final ToolRegistry tools;
    private TelegramBot bot;

    public TelegramBotRunner(Telegram config, AgentTaskQueue queue) {
        this(config, queue, null);
    }

    public TelegramBotRunner(Telegram config, AgentTaskQueue queue, TokenUsageTracker usageTracker) {
        this(config, queue, usageTracker, null);
    }

    public TelegramBotRunner(Telegram config, AgentTaskQueue queue, TokenUsageTracker usageTracker, ToolRegistry tools) {
        this.config = config;
        this.queue = queue;
        this.usageTracker = usageTracker;
        this.tools = tools;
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
                        String command = TelegramPresentation.command(text);
                        String reply;
                        boolean menu = false;
                        boolean markdown = false;
                        switch (command.toLowerCase(Locale.ROOT)) {
                            case "/start", "/menu" -> {
                                reply = TelegramPresentation.WELCOME;
                                menu = true;
                                markdown = true;
                            }
                            case "/help" -> {
                                reply = TelegramPresentation.HELP_TEXT;
                                menu = true;
                                markdown = true;
                            }
                            case "/stats" -> {
                                reply = usageTracker == null ? "Статистика недоступна." :
                                        "📊 **МИИША / Аналитика**\n━━━━━━━━━━━━━━━\n" + Presentation.stats(usageTracker);
                                markdown = true;
                            }
                            case "/tools" -> reply = tools == null ? "Инструменты недоступны." : "🧩 " + Presentation.tools(tools);
                            default -> {
                                AgentResponse response = await(active, message.chat().id(), queue.submit(command));
                                reply = command.equalsIgnoreCase("/new") && response instanceof AgentResponse.Ok
                                        ? "✨ **Новый диалог**\nОбщая сессия CLI и Telegram обновлена." : format(response);
                                markdown = response instanceof AgentResponse.Ok;
                            }
                        }
                        send(active, message.chat().id(), reply, menu, markdown);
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

    public synchronized boolean isRunning() {
        return bot != null;
    }

    private static ReplyKeyboardMarkup keyboard() {
        return new ReplyKeyboardMarkup(
                new KeyboardButton[]{new KeyboardButton(TelegramPresentation.NEW), new KeyboardButton(TelegramPresentation.STATS)},
                new KeyboardButton[]{new KeyboardButton(TelegramPresentation.REMINDERS), new KeyboardButton(TelegramPresentation.CALENDAR)},
                new KeyboardButton[]{new KeyboardButton(TelegramPresentation.HELP), new KeyboardButton(TelegramPresentation.TOOLS)})
                .resizeKeyboard(true);
    }

    private static AgentResponse await(TelegramBot active, long chatId, CompletableFuture<AgentResponse> future) {
        while (!future.isDone()) {
            // Chat actions expire after a few seconds. Refresh while waiting for the shared queue.
            try { active.execute(new SendChatAction(chatId, ChatAction.typing)); }
            catch (RuntimeException e) { log.debug("Telegram typing indicator unavailable"); }
            try { return future.get(4, TimeUnit.SECONDS); }
            catch (TimeoutException ignored) { }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return AgentResponse.error("Ожидание ответа прервано");
            } catch (ExecutionException e) { return AgentResponse.error("Не удалось обработать запрос"); }
        }
        try { return future.join(); }
        catch (RuntimeException e) { return AgentResponse.error("Не удалось обработать запрос"); }
    }

    private static void send(TelegramBot active, long chatId, String text, boolean menu, boolean markdown) {
        List<String> parts = split(text, 4000);
        for (String part : parts) {
            // For a long answer, retain plain text: code fences may cross chunk boundaries.
            boolean html = markdown && parts.size() == 1;
            SendMessage message = new SendMessage(chatId, html ? TelegramPresentation.html(part) : part);
            if (html) message.parseMode(ParseMode.HTML);
            if (menu) message.replyMarkup(keyboard());
            if (active.execute(message).isOk()) continue;
            if (html) {
                SendMessage fallback = new SendMessage(chatId, part);
                if (menu) fallback.replyMarkup(keyboard());
                if (active.execute(fallback).isOk()) continue;
            }
            log.warn("Telegram send failed");
            break;
        }
    }

    private static String format(AgentResponse response) {
        return (response instanceof AgentResponse.Error ? "⚠️ Не удалось выполнить запрос\n\n" : "")
                + Presentation.answer(response);
    }

    /** Sends a proactive reminder to the configured owner, if Telegram is running. */
    public void notifyOwner(String text) {
        TelegramBot active;
        synchronized (this) {
            active = bot;
        }
        if (active == null || text == null || text.isBlank()) return;
        try {
            send(active, config.ownerId(), text, false, false);
        } catch (RuntimeException e) {
            log.warn("Telegram reminder delivery failed: {}", e.getClass().getSimpleName());
        }
    }

    static List<String> split(String text, int limit) {
        return TelegramPresentation.split(text, limit);
    }

    @Override public synchronized void close() {
        if (bot == null) return;
        TelegramBot active = bot;
        bot = null;
        try { active.removeGetUpdatesListener(); }
        finally { active.shutdown(); }
    }
}
