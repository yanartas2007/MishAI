package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.AgentResponse;
import com.mishai.assistant.memory.MemorySession;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;

@Component
public class CliRunner implements CommandLineRunner {

    private static final String PROJECT_NAME = "МИИША";

    private final AgentLoop agentLoop;

    private final MemorySession session;

    public CliRunner(AgentLoop agentLoop, MemorySession session) {
        this.agentLoop = agentLoop;
        this.session = session;
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("=====================================");
        System.out.println(" " + PROJECT_NAME + " — персональный ИИ-ассистент");
        System.out.println(" Введите /new для новой сессии, exit для выхода");
        System.out.println("=====================================");

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                System.out.print(PROJECT_NAME + "> ");
                String line = reader.readLine();
                if (line == null || line.equalsIgnoreCase("exit")) {
                    System.out.println(PROJECT_NAME + ": до встречи");
                    return;
                }
                if (line.isBlank()) {
                    continue;
                }

                if (line.equalsIgnoreCase("/new")) {
                    session.finish();
                    System.out.println(PROJECT_NAME + ": новая сессия");
                    continue;
                }
                session.begin(line);
                AgentResponse response = agentLoop.run(line);
                switch (response) {
                    case AgentResponse.Ok ok -> System.out.println(PROJECT_NAME + ": " + ok.text());
                    case AgentResponse.Error err -> System.err.println(PROJECT_NAME + ": ошибка — " + err.message());
                }
            }
        } finally {
            session.finish();
        }
    }
}