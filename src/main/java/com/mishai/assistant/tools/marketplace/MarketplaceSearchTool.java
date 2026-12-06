package com.mishai.assistant.tools.marketplace;

import com.fasterxml.jackson.databind.JsonNode;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MarketplaceSearchTool implements Tool {

    private final WebClient searxng;

    public MarketplaceSearchTool(WebClient.Builder builder, String searxngBaseUrl) {
        this.searxng = builder.baseUrl(searxngBaseUrl).build();
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "marketplace_search",
                "Ищет товары на Wildberries, Ozon и Яндекс.Маркете через поисковый индекс SearXNG. "
                        + "Возвращает заголовки, сниппеты и ссылки на карточки товаров.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "query", Map.of("type", "string",
                                        "description", "Поисковый запрос (например, 'кроссовки nike 42')"),
                                "marketplace", Map.of("type", "string",
                                        "description", "wildberries, ozon, yandex или all",
                                        "default", "wildberries"),
                                "limit", Map.of("type", "integer",
                                        "description", "Количество результатов на маркетплейс (1-5)",
                                        "default", 5)
                        ),
                        "required", new String[]{"query"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String query = (String) args.get("query");
        String marketplace = args.get("marketplace") instanceof String s
                ? s.toLowerCase() : "wildberries";
        int limit = Math.min(5, Math.max(1,
                args.get("limit") instanceof Number n ? n.intValue() : 5));

        if (query == null || query.isBlank()) return ToolResult.error("query обязателен");

        return switch (marketplace) {
            case "wildberries" -> searchSearxng(query, "wildberries.ru", limit, "Wildberries");
            case "ozon" -> searchSearxng(query, "ozon.ru", limit, "Ozon");
            case "yandex" -> searchSearxng(query, "market.yandex.ru", limit, "Яндекс.Маркет");
            case "all" -> {
                List<String> parts = new ArrayList<>();
                parts.add("=== Wildberries ===");
                parts.add(searchSearxng(query, "wildberries.ru", limit, "Wildberries").output());
                parts.add("\n=== Ozon ===");
                parts.add(searchSearxng(query, "ozon.ru", limit, "Ozon").output());
                parts.add("\n=== Яндекс.Маркет ===");
                parts.add(searchSearxng(query, "market.yandex.ru", limit, "Яндекс.Маркет").output());
                yield ToolResult.ok(String.join("\n", parts));
            }
            default -> ToolResult.error("Неизвестный маркетплейс: " + marketplace
                    + ". Доступны: wildberries, ozon, yandex, all.");
        };
    }

    private ToolResult searchSearxng(String query, String site, int limit, String label) {
        try {
            String q = "site:" + site + " " + query;
            JsonNode root = searxng.get()
                    .uri(uri -> uri.path("/search")
                            .queryParam("q", q)
                            .queryParam("format", "json")
                            .build())
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(15));

            if (root == null || !root.has("results")) {
                return ToolResult.error(label + ": SearXNG вернул пустой ответ");
            }

            JsonNode results = root.get("results");
            if (results.isEmpty()) {
                return ToolResult.ok(label + ": ничего не найдено по запросу «" + query + "»");
            }

            StringBuilder sb = new StringBuilder();
            int count = 0;
            for (JsonNode r : results) {
                if (count >= limit) break;
                String url = r.path("url").asText("");
                if (!url.contains(site)) continue;
                count++;
                String title = r.path("title").asText("(без заголовка)");
                String snippet = r.path("content").asText("").strip();
                if (snippet.length() > 200) snippet = snippet.substring(0, 200) + "…";

                sb.append(count).append(". ").append(title).append("\n");
                if (!snippet.isEmpty()) sb.append("   ").append(snippet).append("\n");
                sb.append("   ").append(url).append("\n\n");
            }
            if (count == 0) {
                return ToolResult.ok(label + ": в результатах не оказалось ссылок на " + site);
            }
            sb.append("(Данные из поискового индекса. Цены и наличие могут быть неактуальны — "
                    + "переходите по ссылке для проверки.)");
            return ToolResult.ok(sb.toString().stripTrailing());
        } catch (RuntimeException e) {
            return ToolResult.error(label + ": " + e.getMessage());
        }
    }
}