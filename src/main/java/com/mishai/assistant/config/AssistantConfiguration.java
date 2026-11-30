package com.mishai.assistant.config;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.ContextManager;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.llm.LiteLlmGatewayClient;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.tools.SimpleToolRegistry;
import com.mishai.assistant.tools.ToolRegistry;
import com.mishai.assistant.tools.echo.EchoTool;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfiguration {

    @Bean
    public ToolRegistry toolRegistry() {
        SimpleToolRegistry registry = new SimpleToolRegistry();
        registry.register(new EchoTool());
        return registry;
    }

    @Bean
    public ContextManager contextManager(AssistantProperties properties) {
        return new InMemoryContextManager(properties.agent().context().maxMessages());
    }

    @Bean
    public AgentLoop agentLoop(LlmGateway gateway,
                               ToolRegistry tools,
                               ContextManager context,
                               AssistantProperties properties) {
        return new AgentLoop(gateway, tools, context, properties.agent().maxIterations());
    }
}