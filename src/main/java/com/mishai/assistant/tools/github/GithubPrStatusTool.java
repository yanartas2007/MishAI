package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.Map;

public class GithubPrStatusTool implements Tool {

    private final GithubClient client;

    public GithubPrStatusTool(GithubClient client) { this.client = client; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition("github_pr_status",
                "Статус пулл-реквеста (owner/name + number).",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "repo", Map.of("type", "string", "description", "owner/name"),
                                "number", Map.of("type", "integer", "description", "Номер PR")
                        ),
                        "required", new String[]{"repo", "number"}
                ));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String repo = (String) args.get("repo");
        int number = args.get("number") instanceof Number n ? n.intValue() : -1;
        if (repo == null || !repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                || repo.contains("..") || number <= 0) {
            return ToolResult.error("repo (owner/name) и положительный number обязательны");
        }
        try {
            JsonNode pr = client.getPullRequest(repo, number);
            if (pr == null || pr.isMissingNode()) return ToolResult.error("PR не найден");
            return ToolResult.ok("PR #" + number + ": " + pr.path("title").asText()
                    + "\nstate=" + pr.path("state").asText()
                    + ", merged=" + pr.path("merged").asBoolean(false)
                    + "\n" + pr.path("html_url").asText());
        } catch (RuntimeException e) {
            return ToolResult.error("GitHub API: " + e.getMessage());
        }
    }
}