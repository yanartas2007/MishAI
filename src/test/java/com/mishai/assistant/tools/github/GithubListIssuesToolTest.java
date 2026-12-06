package com.mishai.assistant.tools.github;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GithubListIssuesToolTest {

    @Test
    void filtersPullRequestsReturnedByIssuesEndpoint() throws Exception {
        GithubClient client = mock(GithubClient.class);
        when(client.listIssues("owner/repo", "open")).thenReturn(new ObjectMapper().readTree("""
                [
                  {"number":1,"title":"Bug","state":"open"},
                  {"number":2,"title":"Feature PR","state":"open","pull_request":{"url":"https://api.github.com/pulls/2"}}
                ]
                """));
        var tool = new GithubListIssuesTool(client);

        var result = tool.execute(Map.of("repo", "owner/repo"));

        assertFalse(result.isError());
        assertTrue(result.output().contains("#1 Bug"));
        assertFalse(result.output().contains("Feature PR"));
    }

    @Test
    void rejectsMalformedRepositoryBeforeCallingClient() {
        GithubClient client = mock(GithubClient.class);
        var tool = new GithubListIssuesTool(client);

        var result = tool.execute(Map.of("repo", "owner/../repo"));

        assertTrue(result.isError());
        verifyNoInteractions(client);
    }
}
