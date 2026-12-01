package com.mishai.assistant.config;

import com.mishai.assistant.core.AgentLoop;
import com.mishai.assistant.core.ContextManager;
import com.mishai.assistant.core.InMemoryContextManager;
import com.mishai.assistant.core.instructions.AgentsMdLoader;
import com.mishai.assistant.llm.LiteLlmGatewayClient;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.skills.SkillLoader;
import com.mishai.assistant.tools.SimpleToolRegistry;
import com.mishai.assistant.tools.ToolRegistry;
import com.mishai.assistant.tools.echo.EchoTool;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mishai.assistant.tools.filesystem.EditFileTool;
import com.mishai.assistant.tools.filesystem.ListDirectoryTool;
import com.mishai.assistant.tools.filesystem.ReadFileTool;
import com.mishai.assistant.tools.filesystem.WriteFileTool;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.file.Path;

@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class AssistantConfiguration {

    @Bean
    public ToolRegistry toolRegistry(ReadFileTool readFileTool,
                                     WriteFileTool writeFileTool,
                                     EditFileTool editFileTool,
                                     ListDirectoryTool listDirectoryTool) {
        SimpleToolRegistry registry = new SimpleToolRegistry();
        registry.register(new EchoTool());
        registry.register(readFileTool);
        registry.register(writeFileTool);
        registry.register(editFileTool);
        registry.register(listDirectoryTool);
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

    @Bean
    public ReadFileTool readFileTool() {
        return new ReadFileTool(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public WriteFileTool writeFileTool() {
        return new WriteFileTool(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public EditFileTool editFileTool() {
        return new EditFileTool(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public ListDirectoryTool listDirectoryTool() {
        return new ListDirectoryTool(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public AgentsMdLoader agentsMdLoader() {
        return new AgentsMdLoader(Path.of(".").toAbsolutePath().normalize());
    }

    @Bean
    public SkillLoader skillLoader() {
        return new SkillLoader(Path.of(".").toAbsolutePath().normalize());
    }
}