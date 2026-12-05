package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

public class GithubClient {

    private final WebClient client;

    public GithubClient(WebClient.Builder builder, String token) {
        this.client = builder
                .baseUrl("https://api.github.com")
                .defaultHeader("Authorization", "token " + (token == null ? "" : token))
                .defaultHeader("Accept", "application/vnd.github.v3+json")
                .defaultHeader("User-Agent", "mishai-agent")
                .build();
    }

    public JsonNode listIssues(String repo, String state) {
        return client.get()
                .uri("/repos/{repo}/issues?state={state}&per_page=10", repo, state)
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }

    public JsonNode createIssue(String repo, String title, String body) {
        return client.post()
                .uri("/repos/{repo}/issues", repo)
                .bodyValue(Map.of("title", title, "body", body == null ? "" : body))
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }

    public JsonNode getPullRequest(String repo, int number) {
        return client.get()
                .uri("/repos/{repo}/pulls/{number}", repo, number)
                .retrieve().bodyToMono(JsonNode.class)
                .block(Duration.ofSeconds(15));
    }
}