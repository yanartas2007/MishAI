package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.interfaces.shared.AgentTaskQueue;
import com.mishai.assistant.interfaces.telegram.TelegramBotRunner;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.io.BufferedReader;
import java.io.InputStreamReader;

@Component
public class CliRunner implements CommandLineRunner {
    private static final String PROJECT_NAME = "МИИША";
    private final AgentTaskQueue queue;
    private final TelegramBotRunner telegram;

    public CliRunner(AgentTaskQueue queue, TelegramBotRunner telegram) {
        this.queue = queue;
        this.telegram = telegram;
    }

    @Override public void run(String... args) throws Exception {
        try {
            telegram.start();
            System.out.println("=====================================");
            System.out.println(" " + PROJECT_NAME + " — персональный ИИ-ассистент");
            System.out.println(" /new — новая общая сессия; exit — остановка обоих интерфейсов");
            System.out.println("=====================================");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
                while (true) {
                    System.out.print(PROJECT_NAME + "> ");
                    String line = reader.readLine();
                    if (line == null || line.strip().equalsIgnoreCase("exit")) {
                        System.out.println(PROJECT_NAME + ": до встречи");
                        return;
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
