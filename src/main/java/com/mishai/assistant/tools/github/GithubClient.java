package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

public class GithubClient {

    private static final String REPOSITORY_PATTERN = "[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+";

    private final WebClient client;

    public GithubClient(WebClient.Builder builder, String token) {
        this(builder, token, "https://api.github.com");
    }

    GithubClient(WebClient.Builder builder, String token, String baseUrl) {
        WebClient.Builder configured = builder.baseUrl(baseUrl)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "mishai-agent");
        if (token != null && !token.isBlank()) {
            configured.defaultHeader("Authorization", "Bearer " + token);
        }
        this.client = configured.build();
    }

    public JsonNode listIssues(String repo, String state) {
        String[] parts = repositoryParts(repo);
        if (!"open".equals(state) && !"closed".equals(state) && !"all".equals(state)) {
            throw new IllegalArgumentException("state must be open, closed or all");
        }
        return client.get()
                .uri("/repos/{owner}/{name}/issues?state={state}&per_page=10", parts[0], parts[1], state)
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }

    public JsonNode createIssue(String repo, String title, String body) {
        String[] parts = repositoryParts(repo);
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Issue title is required");
        return client.post()
                .uri("/repos/{owner}/{name}/issues", parts[0], parts[1])
                .bodyValue(Map.of("title", title, "body", body == null ? "" : body))
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }

    public JsonNode getPullRequest(String repo, int number) {
        String[] parts = repositoryParts(repo);
        if (number <= 0) throw new IllegalArgumentException("Pull request number must be positive");
        return client.get()
                .uri("/repos/{owner}/{name}/pulls/{number}", parts[0], parts[1], number)
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }

    private static String[] repositoryParts(String repo) {
        if (repo == null || !repo.matches(REPOSITORY_PATTERN) || repo.contains("..")) {
            throw new IllegalArgumentException("Repository must have the form owner/name");
        }
        return repo.split("/", 2);
    }
}
