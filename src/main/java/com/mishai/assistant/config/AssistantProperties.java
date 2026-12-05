package com.mishai.assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mishai")
public record AssistantProperties(Llm llm, Agent agent) {

    public AssistantProperties {
        if (llm == null) {
            llm = new Llm(null, null, null, 0);
        }
        if (agent == null) {
            agent = new Agent(0, null);
        }
    }

    public record Llm(String baseUrl, String apiKey, String model, int timeoutSeconds) {
        public Llm {
            if (baseUrl == null) baseUrl = "http://localhost:4000";
            if (apiKey == null) apiKey = "sk-1234";
            if (model == null) model = "deepseek-flash";
            if (timeoutSeconds <= 0) timeoutSeconds = 60;
        }
    }

    public record Agent(int maxIterations, Context context) {
        public Agent {
            if (maxIterations <= 0) maxIterations = 10;
            if (context == null) context = new Context(0);
        }

        public record Context(int maxMessages) {
            public Context {
                if (maxMessages <= 0) maxMessages = 50;
            }
        }
    }
}