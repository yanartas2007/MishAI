package com.mishai.assistant.config;

import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.llm.ChatMessage;
import com.mishai.assistant.llm.ChatResponse;
import com.mishai.assistant.llm.Usage;
import com.mishai.assistant.observability.TokenUsageTracker;
import com.mishai.assistant.observability.UsageTrackingLlmGateway;
import com.mishai.assistant.tools.ToolCall;
import java.util.List;
import java.util.UUID;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.llm.LiteLlmGatewayClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.io.IOException;
import com.mishai.assistant.memory.LongTermMemory;
import com.mishai.assistant.memory.vector.JVectorMemory;

@Configuration
public class LlmConfiguration {

    @Bean
    @Profile("!dev-fake")
    public LlmGateway llmGateway(WebClient.Builder builder,
                                 AssistantProperties properties,
                                 ObjectMapper mapper,
                                 TokenUsageTracker tracker) {
        LlmGateway real = new LiteLlmGatewayClient(builder, properties.llm(), mapper);
        return new UsageTrackingLlmGateway(real, tracker, properties.llm().model());
    }

    @Bean
    @Profile("!dev-fake")
    public LongTermMemory longTermMemory(LlmGateway gateway, AssistantProperties properties) throws IOException {
        return properties.memory().enabled() ? new JVectorMemory(gateway, properties.memory()) : LongTermMemory.disabled();
    }

    @Bean
    @Profile("dev-fake")
    public LongTermMemory fakeLongTermMemory() {
        return LongTermMemory.disabled();
    }

    @Bean
    @Profile("dev-fake")
    public LlmGateway fakeLlmGateway(AssistantProperties properties, TokenUsageTracker tracker) {
        LlmGateway fake;
        if (properties.mcp().enabled()) {
            fake = new FakeLlmGateway(request -> {
                var last = request.messages().getLast();
                if (last instanceof ChatMessage.Tool tool) {
                    return new ChatResponse("MCP result: " + tool.content(),
                            List.of(), new Usage(0, 0, 0));
                }
                if (last instanceof ChatMessage.User user
                        && user.content().equalsIgnoreCase("/demo-mcp")
                        && request.tools().stream().anyMatch(t -> t.name().equals("mcp_demo_add"))) {
                    return new ChatResponse("", List.of(
                            new ToolCall(UUID.randomUUID().toString(), "mcp_demo_add", Map.of("a", 2, "b", 3))),
                            new Usage(0, 0, 0));
                }
                return new ChatResponse("FakeLlmGateway: " + request.messages().size() + " сообщений",
                        List.of(), new Usage(0, 0, 0));
            });
        } else {
            fake = new FakeLlmGateway()
                    .enqueueToolCall("call-1", "echo", Map.of("text", "привет из заглушки"))
                    .enqueueText("готово: инструмент echo сработал");
        }
        return new UsageTrackingLlmGateway(fake, tracker, properties.llm().model());
    }
}