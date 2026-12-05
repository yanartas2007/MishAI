package com.mishai.assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.List;

@ConfigurationProperties(prefix = "mishai")
public record AssistantProperties(Llm llm, Agent agent, Sandbox sandbox, Memory memory, Interfaces interfaces, Mcp mcp, Tools tools) {
    public AssistantProperties {
        if (llm == null) llm = new Llm(null, null, null, 0);
        if (agent == null) agent = new Agent(0, null);
        if (sandbox == null) sandbox = new Sandbox(false, null, null, null, 0, 0, 0);
        if (memory == null) memory = new Memory(false, null, null, 0, 0, 0);
        if (interfaces == null) interfaces = new Interfaces(0, null);
        if (mcp == null) mcp = new Mcp(false, 0, null);
        if (tools == null) tools = new Tools(null, null, null, null, null);
    }

    public record Tools(String webSearchBaseUrl, String remindersFile,
                        String calendarFile, String externalCalendarUrl, String githubToken) {
        public Tools {
            if (webSearchBaseUrl == null) webSearchBaseUrl = "http://localhost:8888";
            if (remindersFile == null) remindersFile = ".mishai/reminders.json";
            if (calendarFile == null) calendarFile = "calendar.ics";
            if (externalCalendarUrl == null) externalCalendarUrl = "";
            if (githubToken == null) githubToken = "";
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
            if (context == null) context = new Context(0, 0, 0, null, null, null);
        }

        public record Context(int maxTokens, double compactionThreshold, int preserveRecent,
                              String tokenizer, String encoding, String summaryModel) {
            public Context {
                if (maxTokens <= 0) maxTokens = 8000;
                if (compactionThreshold <= 0 || compactionThreshold > 1) compactionThreshold = 0.7;
                if (preserveRecent <= 0) preserveRecent = 6;
                if (tokenizer == null) tokenizer = "jtokkit";
                if (encoding == null) encoding = "O200K_BASE";
            }
        }
    }

    public record Sandbox(boolean enabled, String workspace, String linuxImage, String powershellImage,
                          double cpus, int memoryMb, int timeoutSeconds) {
        public Sandbox {
            if (workspace == null) workspace = "workspace";
            if (linuxImage == null) linuxImage = "bash:5.2";
            if (powershellImage == null) powershellImage = "mcr.microsoft.com/powershell:7.4-ubuntu-22.04";
            if (cpus <= 0) cpus = 1;
            if (memoryMb <= 0) memoryMb = 256;
            if (timeoutSeconds <= 0) timeoutSeconds = 30;
        }
    }

    public record Memory(boolean enabled, String path, String embeddingModel, int dimension,
                         int topK, double minScore) {
        public Memory {
            if (path == null) path = ".mishai/memory/index";
            if (embeddingModel == null) embeddingModel = "text-embedding-3-small";
            if (dimension <= 0) dimension = 1536;
            if (topK <= 0) topK = 3;
            if (minScore <= 0 || minScore > 1) minScore = 0.65;
        }
    }

    public record Interfaces(int queueCapacity, Telegram telegram) {
        public Interfaces {
            if (queueCapacity <= 0) queueCapacity = 32;
            if (telegram == null) telegram = new Telegram(false, null, 0);
        }
    }

    public record Telegram(boolean enabled, String token, long ownerId) {
        public Telegram {
            if (token == null) token = "";
        }
        @Override public String toString() {
            return "Telegram[enabled=" + enabled + ", token=<redacted>, ownerId=" + ownerId + "]";
        }
    }

    public record Mcp(boolean enabled, int timeoutSeconds, List<McpServer> servers) {
        public Mcp {
            if (timeoutSeconds <= 0) timeoutSeconds = 15;
            servers = servers == null ? List.of() : List.copyOf(servers);
        }
    }

    public record McpServer(String name, String baseUrl, String endpoint, List<String> allowedTools) {
        public McpServer {
            if (endpoint == null || endpoint.isBlank()) endpoint = "/mcp";
            allowedTools = allowedTools == null ? List.of() : List.copyOf(allowedTools);
        }
    }
}
