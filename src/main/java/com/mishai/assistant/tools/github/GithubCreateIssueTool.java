package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.Map;

public class GithubCreateIssueTool implements Tool {

    private final GithubClient client;

    public GithubCreateIssueTool(GithubClient client) { this.client = client; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition("github_create_issue",
                "Создаёт issue в репозитории (owner/name). Это side effect — используй только по явной просьбе.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "repo", Map.of("type", "string", "description", "owner/name"),
                                "title", Map.of("type", "string", "description", "Заголовок"),
                                "body", Map.of("type", "string", "description", "Описание (может быть пустым)")
                        ),
                        "required", new String[]{"repo", "title"}
                ));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String repo = (String) args.get("repo");
        String title = (String) args.get("title");
        String body = (String) args.getOrDefault("body", "");
        if (repo == null || !repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                || repo.contains("..") || title == null || title.isBlank()) {
            return ToolResult.error("repo (owner/name) и непустой title обязательны");
        }
        try {
            JsonNode issue = client.createIssue(repo, title, body);
            if (issue == null) return ToolResult.error("Пустой ответ GitHub");
            return ToolResult.ok("Issue создано: #" + issue.path("number").asInt()
                    + " " + issue.path("html_url").asText());
        } catch (RuntimeException e) {
            return ToolResult.error("GitHub API: " + e.getMessage());
        }
    }
}