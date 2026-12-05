package com.mishai.assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AgentApplication {
    public static void main(String[] args) {
        // CLI is the foreground lifecycle; close all beans when it exits.
        try (var context = SpringApplication.run(AgentApplication.class, args)) {
            // CommandLineRunner has already returned.
        }
    }
}