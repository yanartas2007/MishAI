package com.mishai.assistant.interfaces.cli;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.AgentResponse;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;

@Component
public class CliRunner implements CommandLineRunner {

    private static final String PROJECT_NAME = "МИИША";

    private final AgentLoop agentLoop;

    public CliRunner(AgentLoop agentLoop) {
        this.agentLoop = agentLoop;
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("=====================================");
        System.out.println(" " + PROJECT_NAME + " — персональный ИИ-ассистент");
        System.out.println(" Введите 'exit' для выхода");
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

                AgentResponse response = agentLoop.run(line);
                switch (response) {
                    case AgentResponse.Ok ok -> System.out.println(PROJECT_NAME + ": " + ok.text());
                    case AgentResponse.Error err -> System.err.println(PROJECT_NAME + ": ошибка — " + err.message());
                }
            }
        }
    }
}