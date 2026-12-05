package com.mishai.assistant.llm;

import com.mishai.assistant.config.AssistantProperties;
import com.mishai.assistant.tools.ToolCall;
import com.mishai.assistant.tools.ToolDefinition;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LiteLlmGatewayClient implements LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(LiteLlmGatewayClient.class);

    private final WebClient webClient;
    private final AssistantProperties.Llm properties;
    private final ObjectMapper mapper;

    public LiteLlmGatewayClient(WebClient.Builder builder,
                                AssistantProperties.Llm properties,
                                ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.webClient = builder
                .baseUrl(properties.baseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.apiKey())
                .build();
    }

    @Override
    public ChatResponse chat(ChatRequest request) throws LlmGatewayException {
        Map<String, Object> body = new HashMap<>();
        body.put("model", request.model() == null || request.model().isBlank() ? properties.model() : request.model());
        body.put("messages", request.messages().stream().map(this::toWireMessage).toList());

        if (request.tools() != null && !request.tools().isEmpty()) {
            body.put("tools", request.tools().stream().map(this::toWireTool).toList());
            body.put("tool_choice", "auto");
        }

        log.debug("POST /v1/chat/completions model={} messages={} tools={}",
                properties.model(), request.messages().size(),
                request.tools() == null ? 0 : request.tools().size());

        try {
            JsonNode response = webClient.post()
                    .uri("/v1/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(properties.timeoutSeconds()));

            if (response == null) {
                throw new LlmGatewayException("Empty response from gateway");
            }
            return parseResponse(response);
        } catch (WebClientResponseException e) {
            throw new LlmGatewayException(
                    "Gateway returned " + e.getStatusCode() + ": " + e.getResponseBodyAsString(), e);
        } catch (LlmGatewayException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new LlmGatewayException("Gateway call failed: " + e.getMessage(), e);
        }
    }

    @Override
    public float[] embed(String model, String text) {
        try {
            JsonNode response = webClient.post().uri("/v1/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("model", model, "input", text))
                    .retrieve().bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(properties.timeoutSeconds()));
            JsonNode vector = response == null ? null : response.path("data").path(0).path("embedding");
            if (vector == null || !vector.isArray() || vector.isEmpty()) {
                throw new LlmGatewayException("Invalid embedding response");
            }
            float[] result = new float[vector.size()];
            for (int i = 0; i < result.length; i++) {
                if (!vector.get(i).isNumber()) throw new LlmGatewayException("Non-numeric embedding");
                result[i] = vector.get(i).floatValue();
                if (!Float.isFinite(result[i])) throw new LlmGatewayException("Non-finite embedding");
            }
            return result;
        } catch (LlmGatewayException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new LlmGatewayException("Embedding request failed", e);
        }
    }

    private Map<String, Object> toWireMessage(ChatMessage message) {
        return switch (message) {
            case ChatMessage.System s -> Map.of("role", "system", "content", s.content());
            case ChatMessage.User u -> Map.of("role", "user", "content", u.content());
            case ChatMessage.Assistant a -> wireAssistant(a);
            case ChatMessage.Tool t -> Map.of(
                    "role", "tool",
                    "tool_call_id", t.toolCallId(),
                    "content", t.content());
        };
    }

    private Map<String, Object> wireAssistant(ChatMessage.Assistant a) {
        Map<String, Object> map = new HashMap<>();
        map.put("role", "assistant");
        map.put("content", a.content() == null ? "" : a.content());
        if (a.toolCalls() != null && !a.toolCalls().isEmpty()) {
            List<Map<String, Object>> wireCalls = a.toolCalls().stream().map(tc -> Map.<String, Object>of(
                    "id", tc.id(),
                    "type", "function",
                    "function", Map.of(
                            "name", tc.name(),
                            "arguments", writeJson(tc.arguments())
                    )
            )).toList();
            map.put("tool_calls", wireCalls);
        }
        return map;
    }

    private Map<String, Object> toWireTool(ToolDefinition def) {
        return Map.of(
                "type", "function",
                "function", Map.of(
                        "name", def.name(),
                        "description", def.description(),
                        "parameters", def.parametersSchema()
                )
        );
    }

    private ChatResponse parseResponse(JsonNode root) {
        JsonNode choice = root.path("choices").path(0);
        if (choice.isMissingNode()) {
            throw new LlmGatewayException("Gateway response has no choices: " + root);
        }

        JsonNode message = choice.path("message");
        JsonNode contentNode = message.path("content");
        String content = contentNode.isMissingNode() || contentNode.isNull() ? "" : contentNode.asText("");

        List<ToolCall> toolCalls = new ArrayList<>();
        JsonNode tcs = message.path("tool_calls");
        if (tcs.isArray()) {
            for (JsonNode tc : tcs) {
                JsonNode fn = tc.path("function");
                toolCalls.add(new ToolCall(
                        tc.path("id").asText(),
                        fn.path("name").asText(),
                        parseArguments(fn.path("arguments").asText("{}"))
                ));
            }
        }

        JsonNode usage = root.path("usage");
        Usage u = new Usage(
                usage.path("prompt_tokens").asInt(0),
                usage.path("completion_tokens").asInt(0),
                usage.path("total_tokens").asInt(0)
        );

        log.debug("Gateway response: content={} toolCalls={} usage={}",
                content.length() > 80 ? content.substring(0, 80) + "..." : content,
                toolCalls.size(), u);

        return new ChatResponse(content, toolCalls, u);
    }

    private Map<String, Object> parseArguments(String json) {
        try {
            return mapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("Failed to parse tool arguments as JSON: {}", json, e);
            return Map.of();
        }
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new LlmGatewayException("Failed to serialize tool arguments", e);
        }
    }
}