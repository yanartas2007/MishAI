package com.mishai.assistant.tools.github;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class GithubClientTest {

    private MockWebServer server;
    private GithubClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = new GithubClient(WebClient.builder(), "test-token", server.url("/").toString());
    }

    @AfterEach
    void tearDown() throws IOException {
        server.close();
    }

    @Test
    void keepsOwnerAndRepositoryAsSeparatePathSegments() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body("[]")
                .build());

        client.listIssues("openai/gpt-4o", "open");

        var request = server.takeRequest();
        assertEquals("/repos/openai/gpt-4o/issues?state=open&per_page=10", request.getTarget());
        assertEquals("Bearer test-token", request.getHeaders().get("Authorization"));
    }

    @Test
    void createsIssueWithExpectedPayload() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body("{\"number\":7}")
                .build());

        client.createIssue("owner/repo", "Bug report", "Details");

        var request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/repos/owner/repo/issues", request.getTarget());
        assertTrue(request.getBody().utf8().contains("\"title\":\"Bug report\""));
    }

    @Test
    void rejectsMalformedRepositoryAndStateBeforeRequest() {
        assertThrows(IllegalArgumentException.class, () -> client.listIssues("owner/../repo", "open"));
        assertThrows(IllegalArgumentException.class, () -> client.listIssues("owner/repo", "unknown"));
        assertEquals(0, server.getRequestCount());
    }
}
