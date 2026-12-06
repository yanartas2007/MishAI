package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.telegram.TelegramBotRunner;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.tools.reminders.ReminderService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Component
public class CliRunner implements CommandLineRunner {
    private static final String PROJECT_NAME = "МИИША";
    private static final DateTimeFormatter REMINDER_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private final AgentTaskQueue queue;
    private final TelegramBotRunner telegram;
    private final TokenUsageTracker usageTracker;
    private final ReminderService reminderService;

    public CliRunner(AgentTaskQueue queue, TelegramBotRunner telegram, TokenUsageTracker usageTracker, ReminderService reminderService) {
        this.queue = queue;
        this.telegram = telegram;
        this.usageTracker = usageTracker;
        this.reminderService = reminderService;
        reminderService.addListener(r -> {
            String when = REMINDER_TIME.format(r.when().atZone(ZoneId.systemDefault()));
            String message = "⏰ Напоминание: " + r.text() + " (" + when + ")";
            System.out.println("\n" + message);
            telegram.notifyOwner(message);
        });
    }

    @Override public void run(String... args) throws Exception {
        try {
            telegram.start();
            reminderService.start();
            System.out.println("=====================================");
            System.out.println(" " + PROJECT_NAME + " — персональный ИИ-ассистент");
            System.out.println(" /new — новая общая сессия; /stats — статистика токенов; /help — помощь; exit — выход");
            System.out.println("=====================================");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
                while (true) {
                    System.out.print(PROJECT_NAME + "> ");
                    System.out.flush();
                    String line = reader.readLine();
                    if (line == null || line.strip().equalsIgnoreCase("exit")) {
                        System.out.println(PROJECT_NAME + ": до встречи");
                        return;
                    }
                    if (line.strip().equalsIgnoreCase("/stats")) {
                        System.out.println(usageTracker.report());
                        continue;
                    }
                    if (line.strip().equalsIgnoreCase("/help")) {
                        System.out.println("Команды: /new — новая сессия, /stats — статистика токенов, /help — помощь, exit — выход.");
                        continue;
                    }
                    if (line.isBlank()) continue;
                    switch (queue.submit(line).join()) {
                        case AgentResponse.Ok ok -> System.out.println(PROJECT_NAME + ": " + ok.text());
                        case AgentResponse.Error err -> System.err.println(PROJECT_NAME + ": ошибка — " + err.message());
                    }

                }
            }
        } finally {
            try { telegram.close(); }
            finally { queue.close(); }
        }
    }
}
