package com.mishai.assistant.tools.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebSearchToolTest {

    private MockWebServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void tearDown() throws IOException {
        server.close();
    }

    @Test
    void parsesSearchResultsAndHonorsRequestedCount() throws Exception {
        server.enqueue(new MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .body("""
                        {"results":[
                          {"title":"First result","url":"https://example.com/1","content":"first snippet"},
                          {"title":"Second result","url":"https://example.com/2","content":"second snippet"}
                        ]}
                        """)
                .build());
        var tool = new WebSearchTool(WebClient.builder(), server.url("/").toString(), new ObjectMapper());

        var result = tool.execute(Map.of("query", "MishAI", "count", 1));

        assertFalse(result.isError(), result.output());
        assertTrue(result.output().contains("First result"));
        assertFalse(result.output().contains("Second result"));
        assertEquals("/search?q=MishAI&format=json", server.takeRequest().getTarget());
    }

    @Test
    void rejectsBlankQueryWithoutMakingHttpRequest() {
        var tool = new WebSearchTool(WebClient.builder(), server.url("/").toString(), new ObjectMapper());

        var result = tool.execute(Map.of("query", "  "));

        assertTrue(result.isError());
        assertEquals(0, server.getRequestCount());
    }
}
