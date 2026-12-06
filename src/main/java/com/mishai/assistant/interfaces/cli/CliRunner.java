package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.config.AssistantProperties;
import com.mishai.assistant.interfaces.presentation.Presentation;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.telegram.TelegramBotRunner;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.tools.ToolRegistry;
import com.mishai.assistant.tools.reminders.ReminderService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Component
public class CliRunner implements CommandLineRunner {
    private static final DateTimeFormatter REMINDER_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private final AgentTaskQueue queue;
    private final TelegramBotRunner telegram;
    private final TokenUsageTracker usageTracker;
    private final ReminderService reminderService;
    private final AssistantProperties properties;
    private final ToolRegistry tools;
    private final boolean demo;
    private final CliPresentation ui;

    public CliRunner(AgentTaskQueue queue, TelegramBotRunner telegram, TokenUsageTracker usageTracker,
                     ReminderService reminderService, AssistantProperties properties,
                     ToolRegistry tools, Environment environment) {
        this.queue = queue;
        this.telegram = telegram;
        this.usageTracker = usageTracker;
        this.reminderService = reminderService;
        this.properties = properties;
        this.tools = tools;
        this.demo = Arrays.asList(environment.getActiveProfiles()).contains("dev-fake");
        boolean color = CliPresentation.colorEnabled(System.getenv("MISHAI_COLOR"),
                System.console() != null && !"dumb".equals(System.getenv("TERM")), System.getenv("NO_COLOR") != null);
        this.ui = new CliPresentation(System.out, color, !"false".equalsIgnoreCase(System.getenv("MISHAI_ANIMATION")));
        reminderService.addListener(r -> {
            String when = REMINDER_TIME.format(r.when().atZone(ZoneId.systemDefault()));
            String message = r.text() + " (" + when + ")";
            ui.message("Напоминание", message);
            telegram.notifyOwner("🔔 Напоминание\n\n" + message);
        });
    }

    @Override public void run(String... args) throws Exception {
        try {
            telegram.start();
            reminderService.start();
            ui.welcome(properties.llm().model(), demo, telegram.isRunning(),
                    properties.memory().enabled() && !demo, tools.definitions().size());
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
                while (true) {
                    ui.prompt();
                    String line = reader.readLine();
                    if (line == null || line.strip().equalsIgnoreCase("exit")) {
                        ui.message("До встречи", "Сохраняю итог сессии, если память включена.");
                        return;
                    }
                    switch (line.strip().toLowerCase(Locale.ROOT)) {
                        case "/stats" -> ui.message("Статистика", Presentation.stats(usageTracker));
                        case "/tools" -> ui.message("Инструменты", Presentation.tools(tools));
                        case "/help", "/menu", "/start" -> ui.message("Команды", Presentation.HELP + "\nexit   — выход");
                        case "" -> { }
                        default -> {
                            long start = System.nanoTime();
                            var response = ui.await(queue.submit(line));
                            ui.reply(response, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
                        }
                    }
                }
            }
        } finally {
            try { telegram.close(); }
            finally { queue.close(); }
        }
    }
}
