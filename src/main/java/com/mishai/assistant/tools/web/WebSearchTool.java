package com.mishai.assistant.tools.web;

import com.mishai.assistant.tools.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.reactive.function.client.WebClient;
import java.time.Duration;
import java.util.*;

public class WebSearchTool implements Tool {

    private final WebClient client;
    private final ObjectMapper mapper;

    public WebSearchTool(WebClient.Builder builder, String baseUrl, ObjectMapper mapper) {
        this.client = builder.baseUrl(baseUrl).build();
        this.mapper = mapper;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "web_search",
                "Ищет информацию в интернете через SearXNG. Возвращает заголовки, URL и сниппеты.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "query", Map.of("type", "string", "description", "Поисковый запрос"),
                                "count", Map.of("type", "integer", "description", "Количество результатов (1-5)", "default", 5)
                        ),
                        "required", new String[]{"query"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String query = (String) args.get("query");
        int count = Math.min(5, Math.max(1, args.get("count") instanceof Number n ? n.intValue() : 5));
        if (query == null || query.isBlank()) return ToolResult.error("query обязателен");

        try {
            JsonNode root = client.get()
                    .uri(uri -> uri.path("/search").queryParam("q", query)
                            .queryParam("format", "json").build())
                    .retrieve().bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(15));

            if (root == null || !root.has("results")) {
                return ToolResult.error("SearXNG вернул пустой ответ");
            }
            StringBuilder sb = new StringBuilder();
            int i = 0;
            for (JsonNode r : root.get("results")) {
                if (i++ >= count) break;
                sb.append(i).append(". ").append(r.path("title").asText("(без заголовка)")).append("\n");
                sb.append("   URL: ").append(r.path("url").asText()).append("\n");
                sb.append("   ").append(r.path("content").asText("")).append("\n\n");
            }
            return sb.isEmpty() ? ToolResult.ok("Ничего не найдено") : ToolResult.ok(sb.toString());
        } catch (RuntimeException e) {
            return ToolResult.error("Поиск не удался: " + e.getMessage());
        }
    }
}