package com.mishai.assistant.tools.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.config.AssistantProperties.Mcp;
import com.mishai.assistant.config.AssistantProperties.McpServer;
import com.mishai.assistant.tools.Tool;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.URI;
import java.time.Duration;
import java.util.*;

/** Startup discovery over Streamable HTTP. Only operator-configured endpoints and tools are exposed. */
public final class McpToolProvider implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(McpToolProvider.class);
    private final List<McpSyncClient> clients = new ArrayList<>();
    private final List<Tool> tools = new ArrayList<>();

    public McpToolProvider(Mcp config, ObjectMapper mapper) {
        if (!config.enabled()) return;
        Set<String> names = new HashSet<>();
        for (McpServer server : config.servers()) {
            try {
                validate(server);
                if (!names.add(server.name())) throw new IllegalArgumentException("Duplicate server name");
                connect(server, config.timeoutSeconds(), mapper);
            } catch (RuntimeException e) {
                log.warn("MCP server {} unavailable: {}", server.name(), e.getClass().getSimpleName());
            }
        }
        if (tools.isEmpty()) log.warn("MCP enabled, but no tools registered");
    }

    private static void validate(McpServer server) {
        if (server.name() == null || !server.name().matches("[a-zA-Z0-9_-]{1,24}")) {
            throw new IllegalArgumentException("Invalid MCP server name");
        }
        URI uri = URI.create(server.baseUrl());
        if (!Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || uri.getPath().equals("/"))) {
            throw new IllegalArgumentException("MCP base URL must be an HTTP(S) origin");
        }
        if (!server.endpoint().startsWith("/") || server.endpoint().startsWith("//")) {
            throw new IllegalArgumentException("Invalid MCP endpoint");
        }
        if (server.allowedTools().isEmpty()) throw new IllegalArgumentException("MCP allowlist required");
    }

    private void connect(McpServer server, int timeout, ObjectMapper mapper) {
        var transport = HttpClientStreamableHttpTransport.builder(server.baseUrl())
                .endpoint(server.endpoint()).build();
        var client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(timeout)).build();
        boolean success = false;
        try {
            client.initialize();
            List<Tool> discovered = new ArrayList<>();
            Set<String> cursors = new HashSet<>();
            Set<String> toolNames = new HashSet<>();
            String cursor = null;
            int pages = 0;
            do {
                if (++pages > 32) throw new IllegalStateException("MCP tool pagination limit exceeded");
                var page = client.listTools(cursor);
                for (var remote : page.tools()) {
                    if (!server.allowedTools().contains(remote.name())) continue;
                    var adapter = new McpToolAdapter(server.name(), remote, client::callTool, mapper);
                    if (!toolNames.add(adapter.definition().name())) throw new IllegalStateException("Duplicate MCP tool");
                    discovered.add(adapter);
                }
                cursor = page.nextCursor();
                if (cursor != null && !cursors.add(cursor)) throw new IllegalStateException("Repeated MCP cursor");
            } while (cursor != null);
            // Prefix collisions between different server/tool name combinations must not replace tools.
            Set<String> registered = new HashSet<>();
            tools.forEach(t -> registered.add(t.definition().name()));
            if (discovered.stream().anyMatch(t -> registered.contains(t.definition().name()))) {
                throw new IllegalStateException("MCP tool name collision");
            }
            if (discovered.isEmpty()) throw new IllegalStateException("No allowed tools discovered");
            clients.add(client);
            tools.addAll(discovered);
            success = true;
            log.info("MCP server {}: {} tools discovered", server.name(), discovered.size());
        } finally {
            if (!success) closeClient(client);
        }
    }

    public List<Tool> tools() { return List.copyOf(tools); }

    @Override public void close() {
        clients.forEach(McpToolProvider::closeClient);
        clients.clear();
    }

    private static void closeClient(McpSyncClient client) {
        try { client.closeGracefully(); }
        catch (RuntimeException e) { log.warn("MCP close failed: {}", e.getClass().getSimpleName()); }
    }
}
