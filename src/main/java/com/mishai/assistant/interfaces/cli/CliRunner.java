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

@Component
public class CliRunner implements CommandLineRunner {
    private static final String PROJECT_NAME = "МИИША";
    private final AgentTaskQueue queue;
    private final TelegramBotRunner telegram;
    private final TokenUsageTracker usageTracker;

    public CliRunner(AgentTaskQueue queue, TelegramBotRunner telegram, TokenUsageTracker usageTracker, ReminderService reminderService) {
        this.queue = queue;
        this.telegram = telegram;
        this.usageTracker = usageTracker;
        reminderService.addListener(r ->
                System.out.println("\n[НАПОМИНАНИЕ] " + r.text() + " (запланировано на " + r.when() + ")"));
    }

    @Override public void run(String... args) throws Exception {
        try {
            telegram.start();
            System.out.println("=====================================");
            System.out.println(" " + PROJECT_NAME + " — персональный ИИ-ассистент");
            System.out.println(" /new — новая общая сессия; exit — остановка обоих интерфейсов; /stats - токены");
            System.out.println("=====================================");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
                while (true) {
                    System.out.print(PROJECT_NAME + "> ");
                    String line = reader.readLine();
                    if (line == null || line.strip().equalsIgnoreCase("exit")) {
                        System.out.println(PROJECT_NAME + ": до встречи");
                        return;
                    }
                    if (line.strip().equalsIgnoreCase("/stats")) {
                        System.out.println(usageTracker.report());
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
