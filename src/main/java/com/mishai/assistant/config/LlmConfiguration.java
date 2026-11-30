package com.mishai.assistant.config;

import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.llm.LiteLlmGatewayClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

@Configuration
public class LlmConfiguration {

    @Bean
    @Profile("!dev-fake")
    public LlmGateway llmGateway(WebClient.Builder builder,
                                 AssistantProperties properties,
                                 ObjectMapper mapper) {
        return new LiteLlmGatewayClient(builder, properties.llm(), mapper);
    }

    @Bean
    @Profile("dev-fake")
    public LlmGateway fakeLlmGateway() {
        return new FakeLlmGateway()
                .enqueueToolCall("call-1", "echo", Map.of("text", "привет из заглушки"))
                .enqueueText("готово: инструмент echo сработал");
    }
}