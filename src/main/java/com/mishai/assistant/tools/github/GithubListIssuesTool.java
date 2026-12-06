package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.util.Map;
import java.util.Optional;

public class GithubListIssuesTool implements Tool {

    private final GithubClient client;

    public GithubListIssuesTool(GithubClient client) { this.client = client; }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition("github_list_issues",
                "Список issues репозитория (owner/name).",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "repo", Map.of("type", "string", "description", "owner/name"),
                                "state", Map.of("type", "string",
                                        "description", "open, closed или all", "default", "open")
                        ),
                        "required", new String[]{"repo"}
                ));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String repo = (String) args.get("repo");
        String state = Optional.ofNullable((String) args.get("state")).orElse("open");
        if (repo == null || !repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+") || repo.contains("..")) {
            return ToolResult.error("repo должен иметь формат owner/name");
        }
        if (!state.equals("open") && !state.equals("closed") && !state.equals("all")) {
            return ToolResult.error("state должен быть open, closed или all");
        }
        try {
            JsonNode issues = client.listIssues(repo, state);
            if (issues == null || !issues.isArray()) return ToolResult.error("Пустой ответ GitHub");
            StringBuilder sb = new StringBuilder();
            for (JsonNode i : issues) {
                // GitHub's Issues API also returns pull requests; keep this tool's
                // output focused on actual issues.
                if (i.has("pull_request")) continue;
                sb.append("#").append(i.path("number").asInt()).append(" ")
                        .append(i.path("title").asText()).append(" [")
                        .append(i.path("state").asText()).append("]\n");
            }
            return sb.isEmpty() ? ToolResult.ok("Issues нет") : ToolResult.ok(sb.toString());
        } catch (RuntimeException e) {
            return ToolResult.error("GitHub API: " + e.getMessage());
        }
    }
}